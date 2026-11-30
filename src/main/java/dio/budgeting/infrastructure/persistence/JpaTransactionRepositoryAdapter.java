package dio.budgeting.infrastructure.persistence;

import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionRepository;
import dio.budgeting.domain.TransactionType;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Adapts the domain repository contract to Spring Data JPA.
 */
@Repository
public class JpaTransactionRepositoryAdapter implements TransactionRepository {

    private final SpringDataTransactionRepository jpa;

    public JpaTransactionRepositoryAdapter(SpringDataTransactionRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Transaction save(Transaction transaction) {
        return jpa.save(TransactionEntity.fromDomain(transaction)).toDomain();
    }

    @Override
    public Optional<Transaction> findById(Long id) {
        return jpa.findById(id).map(TransactionEntity::toDomain);
    }

    @Override
    public List<Transaction> findByPeriod(LocalDate from, LocalDate to, TransactionType type) {
        List<TransactionEntity> entities = type == null
                ? jpa.findByDateBetweenOrderByDateAscIdAsc(from, to)
                : jpa.findByDateBetweenAndTypeOrderByDateAscIdAsc(from, to, type);
        return entities.stream().map(TransactionEntity::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
