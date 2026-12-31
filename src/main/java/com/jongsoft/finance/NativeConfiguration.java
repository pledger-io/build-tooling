package com.jongsoft.finance;

import com.jongsoft.finance.banking.domain.jpa.projection.DailySummaryImpl;
import com.jongsoft.finance.banking.domain.jpa.projection.TripleProjection;
import com.jongsoft.finance.core.domain.jpa.DefaultNamingStrategy;
import io.micronaut.context.ApplicationContextBuilder;
import io.micronaut.context.ApplicationContextConfigurer;
import io.micronaut.context.annotation.ContextConfigurer;
import io.micronaut.core.annotation.ReflectionConfig;
import io.micronaut.core.annotation.TypeHint;
import io.micronaut.core.util.NativeImageUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CopyOnWriteArrayList;

@ContextConfigurer
// Hibernate loads this strategy by name from application-jpa.properties.
@ReflectionConfig(type = DefaultNamingStrategy.class, accessType = TypeHint.AccessType.ALL_PUBLIC_CONSTRUCTORS)
// Hibernate resolves these constructor expressions by name in balance queries.
@ReflectionConfig(type = DailySummaryImpl.class, accessType = TypeHint.AccessType.ALL_PUBLIC_CONSTRUCTORS)
@ReflectionConfig(type = TripleProjection.class, accessType = TypeHint.AccessType.ALL_PUBLIC_CONSTRUCTORS)
// Jackson reads the saved import workflow and transaction embeddings at runtime.
@ReflectionConfig(type = CopyOnWriteArrayList.class, accessType = TypeHint.AccessType.ALL_PUBLIC_CONSTRUCTORS)
@TypeHint(typeNames = {
        "com.jongsoft.finance.exporter.domain.service.transaction.ImportContext",
        "com.jongsoft.finance.exporter.domain.model.ProcessConfiguration",
        "com.jongsoft.finance.exporter.domain.model.ImporterConfiguration",
        "com.jongsoft.finance.exporter.domain.service.csv.CSVConfiguration",
        "com.jongsoft.finance.exporter.domain.service.csv.TransactionTypeIndicator",
        "com.jongsoft.finance.exporter.domain.service.csv.ColumnRole",
        "com.jongsoft.finance.exporter.types.ProcessingStage",
        "dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore",
        "dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore$Entry",
        "dev.langchain4j.store.embedding.inmemory.JacksonInMemoryEmbeddingStoreJsonCodec$EntryMixIn",
        "dev.langchain4j.store.embedding.inmemory.JacksonInMemoryEmbeddingStoreJsonCodec$EmbeddingMixIn",
        "dev.langchain4j.store.embedding.inmemory.JacksonInMemoryEmbeddingStoreJsonCodec$TextSegmentMixin",
        "dev.langchain4j.data.embedding.Embedding",
        "dev.langchain4j.data.segment.TextSegment",
        "dev.langchain4j.data.document.Metadata"
}, accessType = {
        TypeHint.AccessType.ALL_DECLARED_CONSTRUCTORS,
        TypeHint.AccessType.ALL_DECLARED_FIELDS,
        TypeHint.AccessType.ALL_DECLARED_METHODS
})
public final class NativeConfiguration implements ApplicationContextConfigurer {
    // Capture the same database used by Micronaut Flyway during image generation.
    private static final String DATABASE = System.getProperty("pledger.native.database");

    @Override
    public void configure(ApplicationContextBuilder builder) {
        if (NativeImageUtils.inImageRuntimeCode()) {
            builder.defaultEnvironments(DATABASE, "jpa");

            // DJL cannot extract its bundled CPU DLLs over an existing GPU cache directory.
            if (System.getenv("ENGINE_CACHE_DIR") == null && System.getProperty("ENGINE_CACHE_DIR") == null) {
                Path home = Path.of(System.getProperty("user.home"));
                Path base = Files.isWritable(home) ? home : Path.of(System.getProperty("java.io.tmpdir"));
                String cache = System.getenv().getOrDefault("DJL_CACHE_DIR",
                        System.getProperty("DJL_CACHE_DIR", base.resolve(".djl.ai").toString()));
                System.setProperty("ENGINE_CACHE_DIR", Path.of(cache, "pledger-native").toString());
            }
        }
    }
}
