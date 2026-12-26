package com.example.ebankservice;
import org.junit.jupiter.api.*;import org.testcontainers.containers.PostgreSQLContainer;import org.testcontainers.junit.jupiter.Container;import org.testcontainers.junit.jupiter.Testcontainers;import org.flywaydb.core.Flyway;import java.sql.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicInteger;import static org.junit.jupiter.api.Assertions.*;
@Testcontainers(disabledWithoutDocker=true) class ConcurrentOpeningPostgresTest {
 @Container static final PostgreSQLContainer<?> postgres=new PostgreSQLContainer<>("postgres:17-alpine");
 @BeforeAll static void migrate(){Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword()).locations("classpath:db/migration").load().migrate();}
 @Test void shouldPreventConcurrentPendingRequestLimitBypass() throws Exception {String owner="client-concurrent";CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);AtomicInteger success=new AtomicInteger();ExecutorService pool=Executors.newFixedThreadPool(2);List<Future<?>> tasks=new ArrayList<>();for(int i=0;i<2;i++){final int n=i;tasks.add(pool.submit(()->{try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword())){c.setAutoCommit(false);ready.countDown();start.await();try(PreparedStatement p=c.prepareStatement("INSERT INTO account_opening_request(id,owner_subject,account_type,currency,status,idempotency_key) VALUES(?,?,'CURRENT_ACCOUNT','MAD','PENDING',?)")){p.setObject(1,UUID.randomUUID());p.setString(2,owner);p.setString(3,"key-"+n);p.executeUpdate();c.commit();success.incrementAndGet();}catch(SQLException e){c.rollback();}}catch(Exception e){throw new RuntimeException(e);}}));}assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();for(Future<?> f:tasks)f.get(10,TimeUnit.SECONDS);pool.shutdownNow();assertEquals(1,success.get());}
 @Test void shouldPreserveExistingAccountWhenApplyingNewMigrations() throws Exception {
  String schema="account_upgrade_test";
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());Statement s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
  Flyway legacy=Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword()).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target(org.flywaydb.core.api.MigrationVersion.fromVersion("1")).load();
  legacy.migrate();
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());PreparedStatement p=c.prepareStatement("INSERT INTO "+schema+".bank_account(id,balance,type) VALUES('legacy-account',123.45,'CURRENT_ACCOUNT')")){assertEquals(1,p.executeUpdate());}
  Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword()).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").load().migrate();
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());PreparedStatement p=c.prepareStatement("SELECT balance FROM "+schema+".bank_account WHERE id='legacy-account'")){try(ResultSet rs=p.executeQuery()){assertTrue(rs.next());assertEquals(0,new java.math.BigDecimal("123.45").compareTo(rs.getBigDecimal(1)));}}
 }
 @Test void shouldConvertLegacyCurrencyColumnsWithoutChangingValues() throws Exception {
  String schema="currency_upgrade_test";
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());Statement s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
  Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword()).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target(org.flywaydb.core.api.MigrationVersion.fromVersion("2")).load().migrate();
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());Statement s=c.createStatement()){
   s.execute("INSERT INTO "+schema+".account_opening_request(id,owner_subject,account_type,currency,status,idempotency_key) VALUES('00000000-0000-0000-0000-000000000001','client-test','CURRENT_ACCOUNT','MAD','PENDING','currency-test')");
  }
  Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword()).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").load().migrate();
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());PreparedStatement p=c.prepareStatement("SELECT data_type FROM information_schema.columns WHERE table_schema=? AND column_name='currency' AND table_name IN ('account_opening_request','bank_account') ORDER BY table_name")){
   p.setString(1,schema);
   try(ResultSet rs=p.executeQuery()){int count=0;while(rs.next()){assertEquals("character varying",rs.getString(1));count++;}assertEquals(2,count);}
  }
  try(Connection c=DriverManager.getConnection(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword());Statement s=c.createStatement();ResultSet rs=s.executeQuery("SELECT currency FROM "+schema+".account_opening_request WHERE id='00000000-0000-0000-0000-000000000001'")){assertTrue(rs.next());assertEquals("MAD",rs.getString(1));}
 }
}
