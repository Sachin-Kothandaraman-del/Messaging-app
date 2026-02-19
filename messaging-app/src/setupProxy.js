const { createProxyMiddleware } = require('http-proxy-middleware');

/**
 * Proxy /toxicity-api/* to the Flask toxicity server (port 5001).
 * This avoids CORS: the browser talks to the same origin (React dev server),
 * which forwards to 127.0.0.1:5001.
 * Restart "npm start" after changing this file.
 */
function setupProxy(app) {
  app.use(
    '/toxicity-api',
    createProxyMiddleware({
      target: 'http://127.0.0.1:5001',
      changeOrigin: true,
      pathRewrite: { '^/toxicity-api': '' },
      logLevel: 'debug',
    })
  );
}

module.exports = setupProxy;
