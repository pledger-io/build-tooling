package com.jongsoft.finance;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;
import io.micronaut.core.annotation.Order;
import io.micronaut.core.order.Ordered;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;

@Context
@Order(Ordered.HIGHEST_PRECEDENCE)
final class SigningKeyInitializer {
    SigningKeyInitializer(@Value("${micronaut.application.storage.location}") String storage)
            throws IOException, NoSuchAlgorithmException {
        Path directory = Path.of(storage);
        Path key = directory.resolve("rsa-2048bit-key-pair.pem");
        if (Files.exists(key, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }

        Files.createDirectories(directory);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);

        // Write the complete PKCS#1 PEM before publishing it to the JWT reader.
        Path temporary = Files.createTempFile(directory, ".signing-key-", ".tmp");
        try {
            try (var writer = new JcaPEMWriter(Files.newBufferedWriter(temporary, StandardCharsets.US_ASCII))) {
                writer.writeObject(generator.generateKeyPair().getPrivate());
            }
            try {
                Files.move(temporary, key);
            } catch (FileAlreadyExistsException ignored) {
                // Another instance initialized this storage directory first.
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
