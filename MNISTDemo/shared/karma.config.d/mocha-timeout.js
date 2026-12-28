// The shared tests train a model in the browser, which takes longer than Mocha's default of 2 seconds.
// MnistInBrowserTest loads and trains on MNIST and reports nothing while it runs, which on a slow
// machine is longer than the 30 seconds Karma waits for a message from the browser.
config.set({
    browserNoActivityTimeout: 300000,
    client: {
        mocha: {
            timeout: 240000
        }
    }
});
