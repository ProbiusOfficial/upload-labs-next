function pickFile(){document.getElementById('file').click();}
function fileChosen(){var f=document.getElementById('file');var s=document.getElementById('fname');if(f.files.length){s.textContent=f.files[0].name;}else{s.textContent='未选择文件';}}
function filterRows(){var q=document.getElementById('q').value.toLowerCase();document.querySelectorAll('.grid tbody tr').forEach(function(r){r.style.display=r.textContent.toLowerCase().indexOf(q)>=0?'':'none';});}
