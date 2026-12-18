document.addEventListener('submit',function(e){
 if(e.target.method==='post' && /登録|更新|承認|検収/.test(e.target.querySelector('button').textContent)
    && !window.confirm('入力内容を確定しますか？')) e.preventDefault();
});
