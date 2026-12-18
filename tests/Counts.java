package yzr;
import java.sql.*;
public class Counts {
 public static void main(String[] args)throws Exception{
  Connection c=Seed.open();
  try{
   String[] tables={"sites","masters WHERE kind='item'","masters WHERE kind='supplier'","orders","stock"};
   int[] expected={5,5000,500,20000,10000};
   for(int i=0;i<tables.length;i++){
    String count=Seed.rows(c,"SELECT COUNT(*) FROM "+tables[i]).get(0)[0];
    System.out.println(tables[i]+" "+count);
    if(Integer.parseInt(count)!=expected[i])throw new AssertionError();
   }
  }finally{c.close();}
 }
}
