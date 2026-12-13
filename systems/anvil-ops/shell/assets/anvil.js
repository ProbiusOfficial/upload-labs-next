/* Anvil Ops 共享脚本 */
(function(){
  function on(el, ev, fn){ if (el) el.addEventListener(ev, fn); }
  document.querySelectorAll('form[data-confirm]').forEach(function(f){
    on(f, 'submit', function(e){ if (!window.confirm(f.getAttribute('data-confirm'))) e.preventDefault(); });
  });
  document.querySelectorAll('[data-toggle]').forEach(function(el){
    on(el, 'click', function(e){
      e.preventDefault();
      var t = document.querySelector(el.getAttribute('data-toggle'));
      if (t) t.style.display = (t.style.display === 'none' || !t.style.display) ? 'block' : 'none';
    });
  });
})();
