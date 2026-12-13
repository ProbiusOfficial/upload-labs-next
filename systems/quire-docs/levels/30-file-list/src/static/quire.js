// Quire Docs shared shell helpers
(function(){
  'use strict';
  window.qd = {
    api: async function(path, opts){
      opts = opts || {};
      const headers = opts.headers || {};
      if(opts.json !== undefined){
        headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(opts.json);
      }
      const res = await fetch(path, Object.assign({}, opts, {headers: headers, credentials:'same-origin'}));
      const text = await res.text();
      let data;
      try{ data = JSON.parse(text); }catch(e){ data = text; }
      if(!res.ok){
        const err = new Error((data && data.error) ? data.error : ('HTTP ' + res.status));
        err.status = res.status;
        err.data = data;
        throw err;
      }
      return data;
    },
    toast: function(msg, type){
      type = type || 'info';
      let el = document.createElement('div');
      el.className = 'qd-toast qd-toast-' + type;
      el.textContent = msg;
      document.body.appendChild(el);
      setTimeout(function(){ el.classList.add('show'); }, 10);
      setTimeout(function(){
        el.classList.remove('show');
        setTimeout(function(){ el.remove(); }, 300);
      }, 3000);
    },
    fmtBytes: function(n){
      if(n === null || n === undefined) return '';
      n = Number(n);
      if(isNaN(n)) return '';
      if(n < 1024) return n + ' B';
      const units = ['KB','MB','GB','TB'];
      let u = -1;
      do { n = n / 1024; u++; } while(n >= 1024 && u < units.length - 1);
      return n.toFixed(1) + ' ' + units[u];
    },
    fmtTime: function(ts){
      if(!ts) return '';
      const d = new Date(ts);
      if(isNaN(d.getTime())) return String(ts);
      return d.toLocaleString();
    }
  };
  const style = document.createElement('style');
  style.textContent = [
    '.qd-toast{position:fixed;bottom:24px;right:24px;padding:10px 16px;border-radius:6px;background:#111319;color:#fff;font-size:13px;opacity:0;transform:translateY(8px);transition:all .25s;z-index:9999;box-shadow:0 4px 12px rgba(0,0,0,.15)}',
    '.qd-toast.show{opacity:1;transform:translateY(0)}',
    '.qd-toast-success{background:#0d6b3f}',
    '.qd-toast-error{background:#a81c3d}',
    '.qd-toast-info{background:#111319}'
  ].join('
');
  document.head.appendChild(style);
})();
