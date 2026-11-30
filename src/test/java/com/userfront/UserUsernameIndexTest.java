package com.userfront;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class UserUsernameIndexTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void userTableHasUsernameIndex() throws Exception {
        List<String> usernameIndexes = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            for (String table : new String[] {"USER", "user"}) {
                try (ResultSet rs = metaData.getIndexInfo(null, null, table, false, false)) {
                    while (rs.next()) {
                        if ("username".equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                            usernameIndexes.add(rs.getString("INDEX_NAME").toLowerCase());
                        }
                    }
                }
            }
        }
        assertThat(usernameIndexes).contains("idx_user_username");
    }
}
