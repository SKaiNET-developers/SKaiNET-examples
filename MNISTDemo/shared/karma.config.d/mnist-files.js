// Serves the MNIST files that the web build ships (see `fetchMnist` in composeApp/build.gradle.kts)
// at /mnist/, the place the web app loads them from. MnistInBrowserTest trains on them.
// This file is evaluated in build/<js|wasm>/packages/<name>-test/.
const mnistFolder = require('path').resolve(__dirname, '../../../../composeApp/build/generated/mnist/mnist');
config.files.push({ pattern: mnistFolder + '/*.gz', watched: false, included: false, served: true, nocache: false });
config.proxies = Object.assign({}, config.proxies, { '/mnist/': '/absolute' + mnistFolder + '/' });
