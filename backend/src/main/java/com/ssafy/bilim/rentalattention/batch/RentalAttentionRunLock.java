package com.ssafy.bilim.rentalattention.batch;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;

// JobInstance가 달라지는 재집계까지 같은 UTC 기준시각으로 직렬화한다.
// MySQL 세션 잠금이므로 동기 JobOperator 실행이 끝날 때까지 같은 연결을 유지한다.
@Component
@RequiredArgsConstructor
class RentalAttentionRunLock {
    private final DataSource dataSource;

    @FunctionalInterface
    interface Launch {
        JobExecution execute() throws JobExecutionException;
    }

    JobExecution withLock(LocalDateTime at, Launch launch) throws JobExecutionException {
        String key = "bilim:rental-attention:" + at;
        try (var connection = dataSource.getConnection()) {
            if (!execute(connection, "SELECT GET_LOCK(?, 0)", key)) {
                throw new JobExecutionAlreadyRunningException("같은 기준시각의 집계가 실행 중입니다: " + at);
            }
            try {
                return launch.execute();
            } finally {
                // 풀로 반환하기 전에 명시적으로 해제한다.
                try {
                    if (!execute(connection, "SELECT RELEASE_LOCK(?)", key)) {
                        throw new SQLException("집계 잠금 해제 실패");
                    }
                } catch (SQLException e) {
                    connection.abort(Runnable::run);
                    throw e;
                }
            }
        } catch (SQLException e) {
            throw new JobExecutionException("집계 잠금 처리 실패: " + at, e);
        }
    }

    private boolean execute(Connection connection, String sql, String key) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            try (var result = statement.executeQuery()) {
                if (!result.next() || result.getObject(1) == null) {
                    throw new SQLException("집계 잠금 결과를 확인할 수 없습니다.");
                }
                return result.getInt(1) == 1;
            }
        }
    }
}
