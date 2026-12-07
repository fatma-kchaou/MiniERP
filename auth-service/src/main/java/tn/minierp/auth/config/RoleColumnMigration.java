package tn.minierp.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * Les bases créées avant l'ajout du rôle CUSTOMER ont une colonne users.role de type
 * ENUM('ADMIN','MANAGER','CASHIER') (générée par Hibernate sur MySQL) qui refuse 'CUSTOMER'.
 * ddl-auto=update ne modifie pas un type existant : on passe la colonne en VARCHAR(20), une seule fois.
 */
@Component
@Order(0)
public class RoleColumnMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RoleColumnMigration.class);

    private final DataSource dataSource;

    public RoleColumnMigration(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection c = dataSource.getConnection()) {
            String db = c.getMetaData().getDatabaseProductName().toLowerCase();
            if (!db.contains("mysql") && !db.contains("mariadb")) {
                return;
            }
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            String type = jdbc.query("""
                    select data_type from information_schema.columns
                    where table_schema = database() and table_name = 'users' and column_name = 'role'""",
                    rs -> rs.next() ? rs.getString(1) : null);
            if ("enum".equalsIgnoreCase(type)) {
                jdbc.execute("alter table users modify role varchar(20) not null");
                log.info("Colonne users.role convertie en VARCHAR(20) (ajout du rôle CUSTOMER)");
            }
        } catch (Exception e) {
            log.warn("Migration de la colonne users.role impossible : {}", e.getMessage());
        }
    }
}
