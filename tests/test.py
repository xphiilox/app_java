import re, subprocess, secrets
from urllib.request import build_opener, HTTPCookieProcessor
from urllib.parse import urlencode
from urllib.error import HTTPError

url = 'http://127.0.0.1:8080/yzr'
def call(page='', status=200, **data):
    try:
        resp = client.open(url + '?' + page, urlencode(data).encode() if data else None, timeout=20)
        assert resp.status == status
        return resp.read().decode()
    except HTTPError as e:
        if e.code != status:
            print(page, data.get('p'), e.code)
            raise

def login(user,password):
    global client, token
    client = build_opener(HTTPCookieProcessor())
    def csrf(html):
        return re.search("name=csrf value='(.*?)'",html)[1]
    token = csrf(call())
    token = csrf(post('login',login=user,password=password))

def post(p,status=200,**data):
    return call(status=status,p=p,csrf=token,**data)

password = subprocess.check_output(['docker','compose','exec','-T','yzr','cat','/data/initial']).decode().strip()
login('admin',password)
for p in 'home site item supplier dept currency unit users request order approve search receive accept stock transfer count history audit'.split():
    assert 'YZR' in call('p='+p)
print('PASS login and menu')
for p,size in [('site',5),('item',1000),('supplier',100)]:
    assert len(call('p='+p+'&export=1').splitlines()) == size+1
call(status=403,p='request',csrf='bad')
post('item',400,csv='BAD01,取消,個\nBAD02,破棄,INVALID')
assert '<td>BAD01</td>' not in call('p=item&q=BAD01')
post('dept',csv='code,label,unit\nT01,検査課,')
assert '検査課' in call('p=dept&export=1')
print('PASS CSV import/export, rollback and CSRF')
item = 'A-10000'
def balance():
    return int(re.search(r'<td>JP</td><td>A-10000</td><td>A</td><td>(\d+)',call('p=stock&q='+item))[1])
post('count',item=item,bin='A',qty=50)
post('transfer',item=item,bin='A',qty=2,direction='OUT')
post('transfer',400,item=item,bin='A',qty=49,direction='OUT')
assert balance()==48
result=post('request',dept='T01',item=item,qty=5)
oid=re.search('処理完了 (\\d+)',result)[1]
post('accept',400,id=oid)
post('order',id=oid,supplier='JPV1',currency='JPY',price='50.00')
post('approve',id=oid)
post('receive',id=oid)
post('accept',id=oid)
post('accept',400,id=oid)
assert balance()==53 and 'ACCEPT' in call('p=history')
assert 'DONE' in call('p=search&q='+oid)
print('PASS purchasing, stock, history and duplicate prevention')
post('stock')
post('transfer',item=item,bin='A',qty=7,direction='IN')
post('home',site='TH')
assert balance()==53
post('home',site='JP')
assert balance()==60
pw=secrets.token_hex(12)
post('users',login='testview',priv='VIEW',password=pw)
assert 'testview' in call('p=audit')
post('logout')
login('testview',pw)
call('p=users',403)
post('approve',403,id=oid)
assert '利用者認証' in post('logout')
print('PASS deferred sharing, audit, permissions and logout')
