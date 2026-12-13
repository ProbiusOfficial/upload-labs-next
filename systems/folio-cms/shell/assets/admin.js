document.addEventListener('DOMContentLoaded', function () {
  var form = document.getElementById('folio-media-form');
  if (!form) return;
  var input = form.querySelector('input[type=file]');
  var note = document.getElementById('folio-file-note');
  var allowed = ['jpg', 'jpeg', 'png', 'gif', 'webp'];

  function extName(name) {
    var i = name.lastIndexOf('.');
    return i < 0 ? '' : name.slice(i + 1).toLowerCase();
  }

  input.addEventListener('change', function () {
    var file = input.files && input.files[0];
    if (!file) { note.textContent = ''; return; }
    if (allowed.indexOf(extName(file.name)) === -1) {
      input.value = '';
      note.textContent = '仅支持 JPG / PNG / GIF / WebP 格式的图片';
      note.style.color = '#d63638';
      return;
    }
    note.style.color = '#646970';
    note.textContent = file.name + '（' + Math.round(file.size / 1024) + ' KB）';
  });

  form.addEventListener('submit', function (e) {
    if (!input.files || !input.files[0]) {
      e.preventDefault();
      note.textContent = '请先选择要上传的文件';
      note.style.color = '#d63638';
    }
  });
});
