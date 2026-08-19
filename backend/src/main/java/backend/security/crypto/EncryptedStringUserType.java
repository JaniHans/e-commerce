package backend.security.crypto;

import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.usertype.UserType;

import java.io.Serializable;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;

/**
 * Hibernate mapping for at-rest encrypted strings that keeps dirty-checking on plaintext.
 * <p>
 * AES-GCM ciphertext uses a fresh IV on every {@code encrypt()}, so comparing database
 * column values would mark unchanged PII dirty on every flush. {@link #equals(String, String)}
 * and {@link #hashCode(String)} therefore compare the Java (plaintext) values.
 * </p>
 */
public class EncryptedStringUserType implements UserType<String> {

    @Override
    public int getSqlType() {
        return Types.VARCHAR;
    }

    @Override
    public Class<String> returnedClass() {
        return String.class;
    }

    @Override
    public boolean equals(String left, String right) {
        return Objects.equals(left, right);
    }

    @Override
    public int hashCode(String value) {
        return Objects.hashCode(value);
    }

    @Override
    public String nullSafeGet(ResultSet resultSet, int position, WrapperOptions options)
            throws SQLException {
        String stored = resultSet.getString(position);
        if (stored == null || resultSet.wasNull()) {
            return null;
        }
        return CryptoSupport.decrypt(stored);
    }

    @Override
    public void nullSafeSet(PreparedStatement statement, String value, int index, WrapperOptions options)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
            return;
        }
        statement.setString(index, CryptoSupport.encrypt(value));
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public String deepCopy(String value) {
        return value;
    }

    @Override
    public Serializable disassemble(String value) {
        return value;
    }

    @Override
    public String assemble(Serializable cached, Object owner) {
        return (String) cached;
    }

    @Override
    public String replace(String detached, String managed, Object owner) {
        return detached;
    }
}
