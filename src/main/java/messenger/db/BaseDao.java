package messenger.db;
import java.sql.ResultSet;
import java.sql.SQLException;

public abstract class BaseDao<T> {
    protected Database db;
    protected BaseDao(Database db) {
        this.db = db;
    }

    protected abstract T mapRow(ResultSet rs) throws SQLException;
}