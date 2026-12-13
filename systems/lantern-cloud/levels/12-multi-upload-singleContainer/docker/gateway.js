const http = require('http');

// 单容器入口：批次目录内容（/b-<id>/...）交给 Apache，其余交给应用。
http.createServer((req, res) => {
  const edge = req.url.startsWith('/b-');
  const upstream = http.request({
    hostname: '127.0.0.1',
    port: edge ? 80 : 8090,
    path: req.url,
    method: req.method,
    headers: req.headers,
  }, (response) => {
    res.writeHead(response.statusCode, response.headers);
    response.pipe(res);
  });
  upstream.on('error', () => { res.writeHead(502); res.end('service unavailable'); });
  req.pipe(upstream);
}).listen(8080, '0.0.0.0');
