function fmtBytes(n){n=Number(n)||0;if(n<1024)return n+" B";if(n<1048576)return (n/1024).toFixed(1)+" KB";return (n/1048576).toFixed(1)+" MB"}
function pickFile(){var i=document.getElementById("file");if(i)i.click()}
function fileChosen(){var i=document.getElementById("file");var n=document.getElementById("fname");if(i&&n&&i.files.length)n.textContent=i.files[0].name+"（"+fmtBytes(i.files[0].size)+"）"}
function filterRows(){var q=(document.getElementById("q")||{}).value||"";q=q.toLowerCase();document.querySelectorAll("table.grid tbody tr").forEach(function(tr){tr.style.display=tr.textContent.toLowerCase().indexOf(q)>=0?"":"none"})}
