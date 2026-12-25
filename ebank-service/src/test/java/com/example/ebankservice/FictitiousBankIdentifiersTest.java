package com.example.ebankservice;

import com.example.ebankservice.opening.FictitiousBankIdentifiers;
import org.junit.jupiter.api.Test;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class FictitiousBankIdentifiersTest {
 @Test void shouldGenerateUniqueMoroccanDemoIdentifiers(){Set<String> ibans=new HashSet<>();for(int i=0;i<1000;i++){var x=FictitiousBankIdentifiers.generate();assertEquals(24,x.rib().length());assertTrue(x.rib().matches("\\d{24}"));assertTrue(x.iban().matches("MA\\d{26}"));assertEquals(BigInteger.ONE, new BigInteger(x.iban().substring(4)+"1322"+x.iban().substring(2,4)).mod(BigInteger.valueOf(97)));assertTrue(ibans.add(x.iban()));}}
}
