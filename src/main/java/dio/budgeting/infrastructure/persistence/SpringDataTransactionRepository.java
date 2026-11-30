package dio.budgeting.infrastructure.persistence;

import dio.budgeting.domain.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

interface SpringDataTransactionRepository extends JpaRepository<TransactionEntity, Long> {

    List<TransactionEntity> findByDateBetweenOrderByDateAscIdAsc(LocalDate from, LocalDate to);

    List<TransactionEntity> findByDateBetweenAndTypeOrderByDateAscIdAsc(LocalDate from, LocalDate to,
                                                                         TransactionType type);
}
