const webpack = require("webpack");

module.exports = function override(config) {
  config.resolve.fallback = {
    ...config.resolve.fallback,
    stream: require.resolve("stream-browserify"),
    zlib: require.resolve("browserify-zlib"),
    fs: false,
    path: require.resolve("path-browserify"),
    os: require.resolve("os-browserify/browser"),
    net: false,
    tls: false,
    crypto: require.resolve("crypto-browserify"),
    https: require.resolve("https-browserify"),
    http: require.resolve("stream-http"),
  };
  return config;
};
