package com.mailforge.gateway.db;

import com.mailforge.gateway.GatewayConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;

public final class Database {

    public static DataSource connect(GatewayConfig config) {
        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(config.dbUrl());
        hikari.setUsername(config.dbUsername());
        hikari.setPassword(config.dbPassword());
        hikari.setMaximumPoolSize(8);
        hikari.setMinimumIdle(1);
        hikari.setPoolName("gateway");
        hikari.setInitializationFailTimeout(-1);
        hikari.setConnectionTimeout(5000);
        return new HikariDataSource(hikari);
    }

    private Database() {}
}
