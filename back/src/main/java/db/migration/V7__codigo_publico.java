package db.migration;

import com.klasifika.service.CodigoPublico;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Spec 011, RF1 (P2): código público de cada competición. Es una migración en Java y no en SQL porque
 * las competiciones que ya existen tienen que recibir un código generado con SecureRandom, igual que
 * las nuevas; el random() de PostgreSQL no es un generador seguro.
 *
 * <p>Todo va en la misma transacción: columna (nula al principio), relleno, NOT NULL, restricción
 * única y restricción de formato (12 caracteres del alfabeto de los códigos de equipo).
 *
 * <p>Una migración ya aplicada no se repite: si en el futuro cambia {@link CodigoPublico}, esta
 * migración no debe cambiar de comportamiento.
 */
public class V7__codigo_publico extends BaseJavaMigration {

    @Override
    public void migrate(Context contexto) throws SQLException {
        try (Statement sentencia = contexto.getConnection().createStatement()) {
            sentencia.execute("ALTER TABLE competicion ADD COLUMN codigo_publico VARCHAR(12)");
        }
        List<Long> ids = new ArrayList<>();
        try (Statement sentencia = contexto.getConnection().createStatement();
             ResultSet filas = sentencia.executeQuery("SELECT id FROM competicion ORDER BY id")) {
            while (filas.next()) {
                ids.add(filas.getLong(1));
            }
        }
        try (PreparedStatement poner = contexto.getConnection()
                .prepareStatement("UPDATE competicion SET codigo_publico = ? WHERE id = ?")) {
            for (Long id : ids) {
                poner.setString(1, CodigoPublico.nuevo());
                poner.setLong(2, id);
                poner.executeUpdate();
            }
        }
        try (Statement sentencia = contexto.getConnection().createStatement()) {
            sentencia.execute("ALTER TABLE competicion ALTER COLUMN codigo_publico SET NOT NULL");
            sentencia.execute("ALTER TABLE competicion ADD CONSTRAINT uk_competicion_codigo_publico"
                    + " UNIQUE (codigo_publico)");
            sentencia.execute("ALTER TABLE competicion ADD CONSTRAINT ck_competicion_codigo_publico"
                    + " CHECK (codigo_publico ~ '^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{12}$')");
        }
    }
}
