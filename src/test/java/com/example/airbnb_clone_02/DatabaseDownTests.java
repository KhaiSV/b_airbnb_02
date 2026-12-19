package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Behaviour when PostgreSQL cannot be reached. */
class DatabaseDownTests {

    @Test
    void ensureSchemaSkipsEverythingAfterOneFailedProbe() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("connection refused"));

        new UserRepository(jdbc).ensureSchema();

        // Must not try each ALTER/CREATE statement (each would wait for the full 15s connection-timeout).
        verify(jdbc, never()).execute(anyString());
    }

    @Test
    void ensureSchemaRunsAllStatementsWhenDatabaseIsUp() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);

        new UserRepository(jdbc).ensureSchema();

        verify(jdbc, times(7)).execute(anyString());
    }
}
