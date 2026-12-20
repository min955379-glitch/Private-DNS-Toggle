package com.ibrahim.privatednstoggle;
import static org.junit.Assert.*;
import org.junit.Test;
public class DebugLogTest {
 @Test public void hintIsNotTypedValue(){
  assertFalse(DebugLog.hostTextMatches("dns.adguard.com","dns.adguard.com","dns.adguard-dns.com"));
  assertTrue(DebugLog.hostTextMatches("dns.adguard-dns.com","Enter hostname","dns.adguard-dns.com"));
  assertFalse(DebugLog.hostTextMatches(null,"x","dns.adguard-dns.com"));
  assertTrue(DebugLog.hostTextMatches(" DNS.ADGUARD-DNS.COM ",null,"dns.adguard-dns.com"));
 }
}
