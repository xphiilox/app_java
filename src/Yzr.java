package yzr;
import java.io.*;
import java.sql.*;
import java.util.*;
import javax.servlet.*;
import javax.servlet.http.*;
import static yzr.Seed.*;

public class Yzr extends HttpServlet {
 static final String[] pages="home site item supplier dept currency unit users request order approve search receive accept stock transfer count history audit".split(" ");
 static final String[] titles="業務メニュー 工場 品目 仕入先 部門 通貨 単位 ユーザー 購買依頼 発注登録 発注承認 発注一覧・検索 入荷登録 検収処理 在庫照会 入出庫 棚卸 在庫履歴 操作ログ".split(" ");
 static String esc(Object v){return String.valueOf(v).replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
 static void check(boolean ok){if(!ok)throw new IllegalArgumentException();}
 static boolean can(String role,int n){
  if(role.equals("ADMIN"))return true;
  if(n==1||n==7||n==18)return false;
  if(n==10)return role.equals("APPROVER");
  return n==0||n==11||n==14||n==17||role.equals("STAFF");
 }
 static class Screen {
  Connection c;HttpServletRequest r;HttpSession session;
  String user,site,role,page,csrf,detail="";
  int n;
  StringBuilder html=new StringBuilder();
  String get(String k){String v=r.getParameter(k);return v==null?"":v.trim();}
  String value(String k){String v=get(k);check(v.length()>0&&v.length()<=32&&v.matches("[\\p{L}\\p{M}0-9][\\p{L}\\p{M}0-9._/ -]*"));return v;}
  int number(String k,int min){int x=Integer.parseInt(get(k));check(x>=min&&x<=99999999);return x;}
  String[] one(String sql,Object... a)throws Exception{
   List<String[]> list=rows(c,sql,a);check(list.size()==1);return list.get(0);
  }
  void log(String action)throws Exception{exec(c,"INSERT INTO audit(site,login,action_name,detail,stamp) VALUES(?,?,?,?,NOW())",site,user,action,detail);}
  void master(String kind,String code)throws Exception{one("SELECT code FROM masters WHERE site=? AND kind=? AND code=?",site,kind,code);}
  void save(String code,String name,String unit)throws Exception{
   check(name.indexOf(34)<0&&code.matches("[A-Za-z0-9][A-Za-z0-9./_-]{0,31}")&&name.matches("[^,\\p{Cntrl}]{1,80}")&&!name.trim().matches("^[=+@-].*")&&name.trim().length()>0);
   if(n==1){
    check(name.indexOf(34)<0&&code.matches("[A-Z]{2}"));
    exec(c,"INSERT INTO sites VALUES(?,?) ON DUPLICATE KEY UPDATE label=VALUES(label)",code,name);
   }else{
    if(n==2)master("unit",unit);else check(unit.length()==0);
    exec(c,"INSERT INTO masters VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE label=VALUES(label)",site,page,code,name,unit);
    if(n==2)for(String bin:new String[]{"A","B"})exec(c,"INSERT INTO stock VALUES(?,?,?,0,0,NOW()) ON DUPLICATE KEY UPDATE item=VALUES(item)",site,code,bin);
   }
   detail=code;
  }
  void movement(String item,String bin,String reason,int amount,Integer po)throws Exception{
   int old=Integer.parseInt(one("SELECT qty FROM stock WHERE site=? AND item=? AND bin=? FOR UPDATE",site,item,bin)[0]);
   long next=reason.equals("COUNT")?amount:(long)old+amount;
   check(next>=0&&next<=999999999);
   exec(c,"UPDATE stock SET qty=? WHERE site=? AND item=? AND bin=?",next,site,item,bin);
   exec(c,"INSERT INTO moves(site,item,bin,reason,delta,balance,po,login,stamp) VALUES(?,?,?,?,?,?,?,?,NOW())",site,item,bin,reason,next-old,next,po,user);
   detail=item+"/"+bin+" "+reason+" "+next;
  }
  void change()throws Exception{
   if(n==0){
    check(role.equals("ADMIN"));String t=value("site");one("SELECT site FROM sites WHERE site=?",t);
    session.setAttribute("site",t);detail=t;
   }else if(n<=6){
    if(get("csv").length()>0){
     String[] lines=get("csv").split("\\r?\\n");check(lines.length<=501);
     int count=0;
     for(String line:lines){
      if(line.equals("code,label,unit"))continue;
      String[] a=line.split(",",-1);check(a.length==3);save(a[0],a[1],a[2]);count++;
     }
     check(count>0);detail="CSV "+count;
    }else save(value("code"),get("label"),get("unit"));
   }else if(n==7){
    String login=value("login"),priv=value("priv"),salt=token(),pass=get("password");
    check(!login.equals(user)&&Arrays.asList("STAFF","APPROVER","VIEW","ADMIN","OFF").contains(priv));
    check(pass.matches("[!-~]{12,100}"));
    exec(c,"INSERT INTO accounts VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE site=VALUES(site),priv=VALUES(priv),salt=VALUES(salt),digest=VALUES(digest)",login,site,priv,salt,hash(pass,salt));
    detail=login+" "+priv;
   }else if(n==8){
    master("item",value("item"));master("dept",value("dept"));
    exec(c,"INSERT INTO orders(site,dept,item,qty,stage,created) VALUES(?,?,?,?,'REQUEST',NOW())",site,value("dept"),value("item"),number("qty",1));
    detail=one("SELECT LAST_INSERT_ID()")[0];
   }else if(n==9){
    master("supplier",value("supplier"));master("currency",value("currency"));check(get("price").matches("[0-9]{1,12}(\\.[0-9]{1,2})?")&&Double.parseDouble(get("price"))>0);
    check(exec(c,"UPDATE orders SET supplier=?,currency=?,price=?,stage='ORDER' WHERE site=? AND id=? AND stage='REQUEST'",value("supplier"),value("currency"),get("price"),site,number("id",1))==1);
    detail=get("id");
   }else if(n==10||n==12||n==13){
    int id=number("id",1);
    String from=n==10?"ORDER":n==12?"APPROVED":"RECEIVED",to=n==10?"APPROVED":n==12?"RECEIVED":"DONE";
    check(exec(c,"UPDATE orders SET stage=? WHERE site=? AND id=? AND stage=?",to,site,id,from)==1);
    if(n==13){
     String[] o=one("SELECT item,qty FROM orders WHERE id=?",id);
     movement(o[0],"A","ACCEPT",Integer.parseInt(o[1]),id);
    }detail=get("id");
   }else if(n==14){
    check(role.equals("ADMIN")||role.equals("STAFF"));
    exec(c,"UPDATE stock SET shared=qty,synced=NOW() WHERE site=?",site);
   }else if(n==15||n==16){
    boolean out=get("direction").equals("OUT");
    movement(value("item"),value("bin"),n==16?"COUNT":out?"OUT":"IN",number("qty",n==16?0:1)*(out&&n==15?-1:1),null);
   }else check(false);
   log(page);
  }
  String form(String fields,String submit){
   StringBuilder b=new StringBuilder("<form method='post' action='yzr'><input type=hidden name=p value='"+page+"'><input type=hidden name=csrf value='"+csrf+"'>");
   if(fields.length()>0)for(String field:fields.split(" ")){
    String[] a=field.split(":");b.append("<label>"+a[1]+" ");
    if(a.length==3){
     b.append("<select name='"+a[0]+"'>");for(String option:a[2].split(","))b.append("<option>"+option+"</option>");b.append("</select>");
    }else if(a[0].equals("csv"))b.append("<textarea name=csv rows=3 cols=42></textarea>");
    else b.append("<input size=13 name='"+a[0]+"' "+(a[0].equals("password")?"type=password":"")+">");
    b.append("</label> ");
   }
   return b+"<button>"+submit+"</button></form>";
  }
  List<String[]> list(boolean csv)throws Exception{
   String sql="",head="",q=get("q");check(q.length()<=80);
   List<Object> a=new ArrayList<Object>();
   if(n==1){sql="SELECT site,label,'' FROM sites WHERE 1=1";head="コード 名称 －";}
   else if(n<=6){sql="SELECT code,label,unit FROM masters WHERE site=? AND kind=?";a.add(site);a.add(page);head="コード 名称 単位";}
   else if(n==7){sql="SELECT login,site,priv FROM accounts WHERE 1=1";head="ID 拠点 権限";}
   else if(n<=13){
    sql="SELECT id,dept,item,qty,supplier,currency,price,stage,created FROM orders WHERE site=?";a.add(site);
    String stage=n==8||n==9?"REQUEST":n==10?"ORDER":n==12?"APPROVED":n==13?"RECEIVED":"";
    if(stage.length()>0){sql+=" AND stage=?";a.add(stage);}
    head="番号 部門 品目 数量 仕入先 通貨 単価 状態 依頼日時";
   }else if(n<=16){
    sql="SELECT site,item,bin,IF(site=?,qty,shared),synced FROM stock WHERE 1=1";a.add(site);
    if(n!=14){sql+=" AND site=?";a.add(site);}
    head="拠点 品目 棚 数量 最終共有日時";
   }else if(n==17){sql="SELECT id,item,bin,reason,delta,balance,po,login,stamp FROM moves WHERE site=?";a.add(site);head="番号 品目 棚 区分 増減 残数 発注番号 担当 日時";}
   else {sql="SELECT id,site,login,action_name,detail,stamp FROM audit WHERE 1=1";head="番号 拠点 ID 操作 対象 日時";}
   if(q.length()>0){
    sql+=" AND CONCAT_WS(' ',"+(n==1?"site,label":n<=6?"code,label":n==7?"login,site":n<=13?"id,item,supplier,stage":n<=17?"site,item":"login,action_name,detail")+") LIKE ?";
    a.add("%"+q+"%");
   }
   int offset=get("offset").equals("")?0:number("offset",0);
   sql+=n<=7?" ORDER BY 1":n<=13||n>=17?" ORDER BY id DESC":" ORDER BY site,item,bin";
   html.append("<form action=yzr><input type=hidden name=p value='"+page+"'>検索語 <input name=q value='"+esc(q)+"'> <button>検索</button></form>");
   html.append("<table><tr>");for(String h:head.split(" "))html.append("<th>"+h+"</th>");html.append("</tr>");
   List<String[]> data=rows(c,sql+(csv?"":" LIMIT "+offset+",31"),a.toArray());
   if(csv)return data;
   for(int i=0;i<Math.min(data.size(),30);i++){
    html.append("<tr>");for(String v:data.get(i))html.append("<td>"+esc(v)+"</td>");html.append("</tr>");
   }
   String link="?p="+page+"&amp;q="+java.net.URLEncoder.encode(q,"UTF-8")+"&amp;offset=";
   html.append("</table>");
   if(offset>=30)html.append("<a href='"+link+(offset-30)+"'>◀ 前へ</a> ");
   html.append(" "+(offset/30+1)+" 頁 ");
   if(data.size()>30)html.append("<a href='"+link+(offset+30)+"'>次へ ▶</a>");
   return data;
  }
  void view()throws Exception{
   html.append("<div id=nav>");
   for(int i=0;i<pages.length;i++)if(can(role,i))html.append("<a href='?p="+pages[i]+"'"+(i==n?" class=on":"")+">"+titles[i]+"</a> ");
   html.append("</div><h2>"+titles[n]+"</h2>");
   if(session.getAttribute("msg")!=null){html.append("<p>処理完了 "+esc(session.getAttribute("msg"))+"</p>");session.removeAttribute("msg");}
   if(n==0){
    if(role.equals("ADMIN"))html.append(form("site:操作拠点コード","切替"));
    html.append("<h3>購買進捗</h3><table><tr><th>状態</th><th>件数</th></tr>");
    for(String[] row:rows(c,"SELECT stage,COUNT(*) FROM orders WHERE site=? GROUP BY stage",site))html.append("<tr><td>"+esc(row[0])+"</td><td>"+row[1]+"</td></tr>");
    html.append("</table><p>依頼 REQUEST → 発注 ORDER → 承認 APPROVED → 入荷 RECEIVED → 検収 DONE</p>");
    return;
   }
   if(n<=6){
    html.append(form("code:コード label:名称"+(n==2?" unit:単位":""),"登録・更新"));
    html.append("<details><summary>CSV連携</summary><a href='?p="+page+"&amp;export=1'>全件出力</a>"+form("csv:貼付（code,label,unit）","一括登録・更新")+"</details>");
   }
   if(n==7)html.append("自分以外の同じIDは所属・権限・パスワードを上書きします。半角英数字・記号12～100文字。"+form("login:ID priv:権限:STAFF,APPROVER,VIEW,ADMIN,OFF password:新パスワード","登録・更新"));
   if(n==8)html.append(form("dept:部門 item:品目 qty:数量","依頼"));
   if(n==9)html.append(form("id:依頼番号 supplier:仕入先 currency:通貨 price:単価","発注"));
   if(n==10||n==12||n==13)html.append(form("id:発注番号",titles[n]));
   if(n==14){
    html.append("自拠点は現在数、他拠点は最終共有時の数量です。");
    if(role.equals("ADMIN")||role.equals("STAFF"))html.append(form("","自拠点の在庫を共有"));
   }
   if(n==15||n==16)html.append(form("item:品目 bin:棚:A,B "+(n==15?"direction:区分:IN,OUT qty:数量":"qty:実棚数"),"登録"));
   list(false);
  }
  void run(HttpServletResponse res)throws Exception{
   boolean post=r.getMethod().equals("POST");
   session=r.getSession();
   csrf=(String)session.getAttribute("csrf");
   if(csrf==null){csrf=token();session.setAttribute("csrf",csrf);}
   if(post&&!csrf.equals(get("csrf"))){res.sendError(403);return;}
   page=get("p");if(page.equals(""))page="home";
   user=(String)session.getAttribute("user");
   if(user==null){
    page="login";
    if(post){
     String[] a=one("SELECT salt,digest,site,priv FROM accounts WHERE login=?",value("login"));
     check(hash(get("password"),a[0]).equals(a[1])&&!a[3].equals("OFF"));
     session.invalidate();session=r.getSession(true);user=value("login");site=a[2];
     session.setAttribute("user",user);session.setAttribute("auth",a[0]);log("login");c.commit();
     res.sendRedirect("yzr");return;
    }
    html.append("<h2>利用者認証</h2>"+form("login:ユーザーID password:パスワード","ログイン"));
   }else{
    String[] a=one("SELECT site,priv,salt FROM accounts WHERE login=?",user);
    role=a[1];site=a[0];
    if(!a[2].equals(session.getAttribute("auth"))||role.equals("OFF")){session.invalidate();res.sendRedirect("yzr");return;}
    if(role.equals("ADMIN")&&session.getAttribute("site")!=null)site=(String)session.getAttribute("site");
    if(post&&page.equals("logout")){log("logout");c.commit();session.invalidate();res.sendRedirect("yzr");return;}
    n=Arrays.asList(pages).indexOf(page);
    if(n<0||!can(role,n)){res.sendError(403);return;}
    if(post){
     change();c.commit();session.setAttribute("msg",detail);res.sendRedirect("yzr?p="+page);return;
    }
    if(get("export").equals("1")&&n>=1&&n<=6){
     List<String[]> data=list(true);log("export-"+page);c.commit();
     res.setContentType("text/csv;charset=UTF-8");res.setHeader("Content-Disposition","attachment; filename="+page+".csv");
     PrintWriter w=res.getWriter();w.print("code,label,unit\r\n");
     for(String[] row:data)w.print(row[0]+","+row[1]+","+row[2]+"\r\n");
     return;
    }
    html.append("<div class=bar>"+esc(site)+" ｜ "+esc(user)+" ("+role+") ");
    page="logout";html.append(form("","ログアウト")+"</div>");page=pages[n];view();
   }
   r.setAttribute("body",html.toString());
   r.getRequestDispatcher("/WEB-INF/main.jsp").forward(r,res);
  }
 }
 protected void service(HttpServletRequest req,HttpServletResponse res)throws IOException{
  if(!("127.0.0.1".equals(req.getServerName())||"localhost".equalsIgnoreCase(req.getServerName()))){res.sendError(403);return;}
  if(!req.getMethod().equals("POST")&&!req.getMethod().equals("GET")){res.sendError(405);return;}
  req.setCharacterEncoding("UTF-8");res.setContentType("text/html;charset=UTF-8");
  res.setHeader("Cache-Control","no-store");res.setHeader("X-Content-Type-Options","nosniff");
  res.setHeader("Content-Security-Policy","default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'");
  Screen s=new Screen();s.r=req;
  try{s.c=open();s.run(res);}
  catch(Exception e){
   if(!(e instanceof IllegalArgumentException))log("YZR",e);
   if(!res.isCommitted()){res.setStatus(e instanceof IllegalArgumentException?400:500);res.getWriter().print("処理できません。認証情報・入力値・マスター・処理状態を確認してください。 <a href='yzr'>戻る</a>");}
  }finally{if(s.c!=null)try{s.c.rollback();s.c.close();}catch(SQLException e){log("DB",e);}}
 }
}
