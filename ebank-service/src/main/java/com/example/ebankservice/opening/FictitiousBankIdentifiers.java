package com.example.ebankservice.opening;

import java.math.BigInteger;
import java.security.SecureRandom;

/** Generates syntactically structured Moroccan demo coordinates that must never be used for payments. */
public final class FictitiousBankIdentifiers {
 private static final SecureRandom RANDOM=new SecureRandom();
 private FictitiousBankIdentifiers(){}
 public record Identifiers(String rib,String iban){}
 public static Identifiers generate(){
  String bank="999",branch="999",account=randomDigits(16);
  String base=bank+branch+account;
  String rib=base+String.format("%02d",new BigInteger(base).mod(BigInteger.valueOf(97)).intValue());
  String rearranged=rib+"MA00";
  String numeric=rearranged.substring(4)+"1322"+"00";
  int check=98-new BigInteger(numeric).mod(BigInteger.valueOf(97)).intValue();
  return new Identifiers(rib,"MA"+String.format("%02d",check)+rib);
 }
 private static String randomDigits(int count){StringBuilder b=new StringBuilder(count);for(int i=0;i<count;i++)b.append(RANDOM.nextInt(10));return b.toString();}
}
