package dio.budgeting.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository contract owned by the domain. Implemented by infrastructure adapters.
 */
public interface TransactionRepository {

    Transaction save(Transaction transaction);

    Optional<Transaction> findById(Long id);

    /**
     * Finds transactions dated within [from, to] (inclusive), optionally filtered by type.
     * A null type means any type. Results are ordered by date.
     */
    List<Transaction> findByPeriod(LocalDate from, LocalDate to, TransactionType type);

    void deleteById(Long id);
}
