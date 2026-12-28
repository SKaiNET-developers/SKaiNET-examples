// The shared tests train a model in the browser, which can take longer than Mocha's default of 2 seconds.
config.set({
    client: {
        mocha: {
            timeout: 120000
        }
    }
});
