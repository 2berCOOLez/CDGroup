if (config.mode === 'production') {
    const { SourceMapDevToolPlugin } = require('webpack');
    config.plugins = config.plugins.filter(plugin => !(plugin instanceof SourceMapDevToolPlugin));
    config.module.rules = config.module.rules.filter(rule => !rule.use?.includes('source-map-loader'));
    config.devtool = false;
    config.output.chunkFilename = '[id].[contenthash].js';
}
