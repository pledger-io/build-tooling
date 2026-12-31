const {app, BrowserWindow} = require('electron');
const {spawn} = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const {createServer} = require('node:net');
const {setTimeout: delay} = require('node:timers/promises');

const resources = path.join(__dirname, 'resources');
const server = app.isPackaged
    ? path.join(process.resourcesPath, 'server')
    : path.resolve(__dirname, '../../../build/native/nativeCompile');
const host = '127.0.0.1';
const port = 8080;
const origin = `http://${host}:${port}`;
let backend;
let mainWindow;
let quitting = false;

function stopBackend() {
    if (backend && !backend.killed && backend.exitCode === null) {
        backend.kill();
    }
}

function showFailure(error) {
    if (quitting || !mainWindow || mainWindow.isDestroyed()) return;
    console.error(error);
    quitting = true;
    stopBackend();
    mainWindow.loadFile(path.join(resources, 'failed.html'));
    setTimeout(() => app.quit(), 5000);
}

function startBackend() {
    const storage = path.join(app.getPath('userData'), 'storage');
    const logs = path.join(storage, 'logs');
    fs.mkdirSync(logs, {recursive: true});
    const log = fs.openSync(path.join(logs, 'server.log'), 'w');
    try {
        backend = spawn(path.join(server, 'pledger-application.exe'), [], {
            cwd: server,
            windowsHide: true,
            stdio: ['ignore', log, log],
            env: {
                ...process.env,
                MICRONAUT_APPLICATION_STORAGE_LOCATION: storage,
                MICRONAUT_ENVIRONMENTS: 'h2,jpa',
                MICRONAUT_SERVER_HOST: host,
                MICRONAUT_SERVER_PORT: String(port),
                SINGLE_USER_ENABLED: 'true'
            }
        });
    } finally {
        fs.closeSync(log);
    }
    backend.once('error', showFailure);
    backend.once('exit', code => showFailure(new Error(`Backend exited with code ${code}`)));
}

async function start() {
    mainWindow = new BrowserWindow({
        title: 'Pledger.io: Personal Finance Manager',
        width: 1300,
        height: 900,
        autoHideMenuBar: true,
        center: true,
        icon: path.join(resources, 'icon.png')
    });
    mainWindow.on('closed', () => { mainWindow = null; });
    await mainWindow.loadFile(path.join(resources, 'index.html'));
    // Refuse to open an unrelated service already listening on the desktop port.
    await new Promise((resolve, reject) => {
        const probe = createServer();
        probe.once('error', reject);
        probe.listen(port, host, () => probe.close(resolve));
    });
    if (quitting) return;

    startBackend();
    for (let attempt = 0; attempt < 100 && !quitting; attempt++) {
        const response = await fetch(origin + '/health', {signal: AbortSignal.timeout(1000)})
            .catch(() => null);
        if (response?.ok && !quitting) {
            return mainWindow.loadURL(origin + '/ui/dashboard');
        }
        await delay(500);
    }
    if (!quitting) throw new Error('Backend startup timed out');
}

if (!app.requestSingleInstanceLock()) {
    app.quit();
} else {
    app.on('second-instance', () => {
        if (mainWindow?.isMinimized()) mainWindow.restore();
        mainWindow?.focus();
    });
    app.on('window-all-closed', () => app.quit());
    app.on('before-quit', () => {
        quitting = true;
        stopBackend();
    });
    app.whenReady().then(start).catch(showFailure);
}
