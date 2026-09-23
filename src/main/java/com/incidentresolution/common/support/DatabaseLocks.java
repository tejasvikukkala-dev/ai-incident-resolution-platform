package com.incidentresolution.common.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DatabaseLocks {
    private final JdbcTemplate jdbc;
    public DatabaseLocks(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    /** Transaction-scoped cross-instance lock; hash collisions only serialize unrelated work. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void acquire(String key) {
        jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))", rs -> { }, key);
    }
}
