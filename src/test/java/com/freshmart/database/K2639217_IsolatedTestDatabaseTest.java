package com.freshmart.database;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M08-D07 Fail-Closed Test Isolation Verification")
class K2639217_IsolatedTestDatabaseTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Negative 01 - Reject missing explicit test configuration without permanent fallback")
    void testRejectMissingConfig() {
        IllegalStateException ex1 = assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.resolveExplicitConfigPath(null, null));
        assertTrue(ex1.getMessage().contains("prohibited"));

        IllegalStateException ex2 = assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.resolveExplicitConfigPath("   ", ""));
        assertTrue(ex2.getMessage().contains("prohibited"));
    }

    @Test
    @DisplayName("Negative 02 - Reject permanent config/database.properties path and unavailable file")
    void testRejectPermanentAndUnavailablePaths() {
        assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.resolveExplicitConfigPath("config/database.properties", null));
        assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.resolveExplicitConfigPath(null, "config\\database.properties"));
        assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.resolveExplicitConfigPath(
                        tempDir.resolve("missing_isolated.properties").toString(), null));
    }

    @Test
    @DisplayName("Negative 03 - Reject permanent freshmart_db, wrong isolated name, and non-restricted account")
    void testRejectWrongDatabaseNameAndPrivilegedAccount() throws Exception {
        Path permTarget = tempDir.resolve("perm_target.properties");
        Files.writeString(permTarget,
                "db.url=jdbc:mariadb://127.0.0.1:3306/freshmart_db\n"
                        + "db.username=freshmart_inst_test\n"
                        + "db.password=dummy\n");
        IllegalStateException permEx = assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.loadVerifiedConfigFromPath(permTarget.toString()));
        assertTrue(permEx.getMessage().contains("freshmart_installation_test"));

        Path wrongName = tempDir.resolve("wrong_name.properties");
        Files.writeString(wrongName,
                "db.url=jdbc:mariadb://127.0.0.1:3306/freshmart_other_test\n"
                        + "db.username=freshmart_inst_test\n"
                        + "db.password=dummy\n");
        assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.loadVerifiedConfigFromPath(wrongName.toString()));

        Path rootUser = tempDir.resolve("root_user.properties");
        Files.writeString(rootUser,
                "db.url=jdbc:mariadb://127.0.0.1:3306/freshmart_installation_test\n"
                        + "db.username=root\n"
                        + "db.password=dummy\n");
        IllegalStateException userEx = assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.loadVerifiedConfigFromPath(rootUser.toString()));
        assertTrue(userEx.getMessage().contains("freshmart_inst_test"));
    }

    @Test
    @DisplayName("Negative 04 - Reject unexpected connected database from live SELECT DATABASE() check")
    void testRejectUnexpectedConnectedDatabaseViaTestDouble() {
        ResultSet fakeRs = (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "next":
                            return true;
                        case "getString":
                            return "freshmart_db";
                        case "close":
                            return null;
                        default:
                            return null;
                    }
                });
        Statement fakeStmt = (Statement) Proxy.newProxyInstance(
                Statement.class.getClassLoader(),
                new Class<?>[]{Statement.class},
                (proxy, method, args) -> {
                    if ("executeQuery".equals(method.getName())) {
                        return fakeRs;
                    }
                    return null;
                });
        Connection fakeConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("createStatement".equals(method.getName())) {
                        return fakeStmt;
                    }
                    return null;
                });

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> K2639217_IsolatedTestDatabase.verifyLiveConnection(fakeConn));
        assertTrue(ex.getMessage().contains("freshmart_db"));
    }

    @Test
    @DisplayName("Positive - Verified isolated connection targets freshmart_installation_test with restricted grants")
    void testVerifiedIsolatedConnectionAndRestrictedGrants() throws SQLException {
        try (Connection conn = K2639217_IsolatedTestDatabase.openVerifiedConnection()) {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
                assertTrue(rs.next());
                assertEquals("freshmart_installation_test", rs.getString(1));
            }

            List<String> grants = new ArrayList<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SHOW GRANTS FOR CURRENT_USER()")) {
                while (rs.next()) {
                    grants.add(rs.getString(1));
                }
            }
            assertFalse(grants.isEmpty());
            assertTrue(grants.stream().anyMatch(g -> g.contains("freshmart_installation_test")));
            assertTrue(grants.stream().noneMatch(g -> g.contains("freshmart_db")));
            assertTrue(grants.stream().noneMatch(g -> g.contains("ALL PRIVILEGES ON *.*")));
        }
    }
}
