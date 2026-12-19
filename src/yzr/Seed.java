package yzr;
import java.io.*;
import java.sql.*;
import java.util.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;

public class Seed {
 static Connection open() throws Exception {
  Class.forName("com.mysql.jdbc.Driver");
  Scanner f=new Scanner(new File("/data/key"));
  String key=f.next(); f.close();
  Connection c=DriverManager.getConnection("jdbc:mysql://127.0.0.1/yzr?useUnicode=true&characterEncoding=UTF-8&rewriteBatchedStatements=true&allowLoadLocalInfile=false","yzr",key);
  c.setAutoCommit(false); return c;
 }
 static String hex(byte[] a){
  StringBuilder s=new StringBuilder();
  for(byte b:a)s.append(String.format("%02x",b&255));
  return s.toString();
 }
 static String token(){byte[] b=new byte[16];new SecureRandom().nextBytes(b);return hex(b);}
 static String hash(String pass,String salt)throws Exception{
  return hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(new PBEKeySpec(pass.toCharArray(),salt.getBytes("US-ASCII"),150000,256)).getEncoded());
 }
 static PreparedStatement bind(PreparedStatement p,Object... a)throws Exception{
  for(int i=0;i<a.length;i++)p.setObject(i+1,a[i]);return p;
 }
 static int exec(Connection c,String sql,Object... a)throws Exception{
  PreparedStatement p=bind(c.prepareStatement(sql),a);
  try{return p.executeUpdate();}finally{p.close();}
 }
 static List<String[]> rows(Connection c,String sql,Object... a)throws Exception{
  PreparedStatement p=bind(c.prepareStatement(sql),a);
  try{
   ResultSet r=p.executeQuery();List<String[]> out=new ArrayList<String[]>();
   while(r.next()){
    String[] row=new String[r.getMetaData().getColumnCount()];
    for(int i=0;i<row.length;i++){String v=r.getString(i+1);row[i]=v==null?"":v;}
    out.add(row);
   }return out;
  }finally{p.close();}
 }
 public static void main(String[] args)throws Exception{
  Connection c=null;
  for(int i=0;i<60;i++)try{c=open();break;}catch(SQLException e){if(i==59)throw e;Thread.sleep(1000);}
  try{
   if(!rows(c,"SELECT site FROM sites").isEmpty())return;
   String password=token(),salt=token();
   FileWriter file=new FileWriter("/data/initial");file.write(password+"\n");file.close();
   String[] sites={"JP","TH","PH","US","DE"}, names={"日本本社・工場","โรงงานไทย","Philippines Plant","US Plant","Werk Deutschland"};
   String[] units={"個","PCS","pc","EA","Stk"}, currencies={"JPY","THB","PHP","USD","EUR"};
   String[] parts={"軸受 ","BEARING-","Bearing ","Bearing ","Lager "}, firms={"星環部材 ","Orbit Parts Co. ","ORBIT PARTS ","Orbit Parts Co. ","Orbit Teile "};
   PreparedStatement m=c.prepareStatement("INSERT INTO masters VALUES(?,?,?,?,?)"),s=c.prepareStatement("INSERT INTO stock VALUES(?,?,?,?,?,NOW())"),o=c.prepareStatement("INSERT INTO orders(site,dept,item,qty,supplier,currency,price,stage,created) VALUES(?,'D01',?,?,?,?,?,?,DATE_ADD('2009-04-01',INTERVAL ? DAY))");
   for(int j=0;j<5;j++){
    String t=sites[j],u=units[j],v=currencies[j];
    exec(c,"INSERT INTO sites VALUES(?,?)",t,names[j]);
    bind(m,t,"unit",u,u,"").addBatch();bind(m,t,"currency",v,v,"").addBatch();bind(m,t,"dept","D01",j==0?"製造部":"Production","").addBatch();
    for(int i=0;i<100;i++)bind(m,t,"supplier",t+"V"+i,firms[j]+(i%95),"").addBatch();
    for(int i=0;i<1000;i++){
     String code=new String[]{"A-"+(10000+i),"TH"+i,"P/"+(2000+i),""+(700000+i),"DE.L."+i}[j];
     bind(m,t,"item",code,parts[j]+"BR"+(1000+i%970),u).addBatch();
     for(String b:new String[]{"A","B"})bind(s,t,code,b,100+i%80,90+i%80).addBatch();
     for(int k=0;k<4;k++)bind(o,t,code,1+i%40,t+"V"+(i%100),v,10+i%300,new String[]{"ORDER","APPROVED","RECEIVED","DONE"}[k],i%365).addBatch();
    }
    m.executeBatch();s.executeBatch();o.executeBatch();
   }
   exec(c,"INSERT INTO accounts VALUES('admin','JP','ADMIN',?,?)",salt,hash(password,salt));
   c.commit();
  }finally{c.close();}
 }
}
