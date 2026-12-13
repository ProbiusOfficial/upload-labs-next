'use strict';

// 仅用于本地靶场的极简 multipart 解析；不依赖第三方包。
function parseMultipart(req, limit) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (c) => {
      size += c.length;
      if (limit && size > limit) {
        reject(Object.assign(new Error('too large'), { code: 'size' }));
        req.destroy();
        return;
      }
      chunks.push(c);
    });
    req.on('end', () => {
      const ct = req.headers['content-type'] || '';
      const m = /boundary=(?:"([^"]+)"|([^;]+))/i.exec(ct);
      if (!m) return resolve({ fields: {}, files: {} });
      const boundary = '--' + (m[1] || m[2]).trim();
      const body = Buffer.concat(chunks).toString('latin1');
      const fields = {};
      const files = {};
      const parts = body.split(boundary).slice(1, -1);
      for (const part of parts) {
        const idx = part.indexOf('\r\n\r\n');
        if (idx < 0) continue;
        const head = part.slice(0, idx);
        let data = part.slice(idx + 4);
        if (data.endsWith('\r\n')) data = data.slice(0, -2);
        const nameM = /name="([^"]*)"/i.exec(head);
        if (!nameM) continue;
        const name = nameM[1];
        const fileM = /filename="([^"]*)"/i.exec(head);
        if (fileM) {
          const typeM = /Content-Type:\s*([^\r\n]+)/i.exec(head);
          files[name] = {
            filename: fileM[1].replace(/\\/g, '/').split('/').pop(),
            type: typeM ? typeM[1].trim() : '',
            data: Buffer.from(data, 'latin1'),
          };
        } else {
          fields[name] = Buffer.from(data, 'latin1').toString('utf8');
        }
      }
      resolve({ fields, files });
    });
    req.on('error', reject);
  });
}

module.exports = { parseMultipart };
