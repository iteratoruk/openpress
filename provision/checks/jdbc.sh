# Run in the guest as miles: succeeds when a Java program reaches PostgreSQL
# through the JDBC 2 driver. Used by step 90-pgjdbc and by the provisioning test.
#
# It makes a table in the test database, which the boot vacuums in the
# background (step 87-vacuum), and in PostgreSQL 6.5 a vacuum that meets
# a table being made wrecks the database: on 12 December 2026 the
# provisioning test ran this a minute after a boot and did exactly that.
# So it waits, up to ten minutes, until no vacuum is running.
set -e
i=0
while ps ax | grep "[v]acuum" >/dev/null && [ $i -lt 120 ]; do
  sleep 5
  i=`expr $i + 1`
done
rm -rf /tmp/jdbc-check && mkdir /tmp/jdbc-check && cd /tmp/jdbc-check
cat > JdbcCheck.java <<'JAVA'
import java.sql.*;
public class JdbcCheck {
    public static void main(String[] args) throws Exception {
        Class.forName("postgresql.Driver");
        Connection c = DriverManager.getConnection(
                "jdbc:postgresql://127.0.0.1/openpress_test", "openpress", "password");
        System.out.println("JDBC " + c.getMetaData().getDriverMajorVersion()
                + "." + c.getMetaData().getDriverMinorVersion()
                + " " + c.getClass().getName());
        Statement s = c.createStatement();
        try {
            s.executeUpdate("drop table jdbc_check");
        } catch (SQLException noneLeftOver) {
        }
        // executeBatch is JDBC 2. In this driver it commits what it has
        // done, whatever the connection's setting, so nothing here counts
        // on a rollback to clear up.
        s.executeUpdate("create table jdbc_check (n int4)");
        s.addBatch("insert into jdbc_check values (40)");
        s.addBatch("insert into jdbc_check values (2)");
        s.executeBatch();
        ResultSet r = s.executeQuery("select sum(n) from jdbc_check");
        r.next();
        System.out.println("answer " + r.getInt(1));
        s.executeUpdate("drop table jdbc_check");
        c.close();
    }
}
JAVA
javac -classpath /usr/local/lib/postgresql.jar JdbcCheck.java
java -classpath .:/usr/local/lib/postgresql.jar JdbcCheck > out 2>&1 || { cat out; exit 1; }
cat out
grep "postgresql.jdbc2.Connection" out >/dev/null && grep "answer 42" out >/dev/null
cd /; rm -rf /tmp/jdbc-check
