package dio.budgeting.application;

import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionRepository;
import dio.budgeting.domain.TransactionType;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

class InMemoryTransactionRepository implements TransactionRepository {

    private final Map<Long, Transaction> store = new TreeMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public Transaction save(Transaction t) {
        Long id = t.id() == null ? sequence.incrementAndGet() : t.id();
        Transaction saved = new Transaction(id, t.description(), t.amount(), t.type(), t.category(), t.date());
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<Transaction> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Transaction> findByPeriod(LocalDate from, LocalDate to, TransactionType type) {
        return store.values().stream()
                .filter(t -> !t.date().isBefore(from) && !t.date().isAfter(to))
                .filter(t -> type == null || t.type() == type)
                .sorted(Comparator.comparing(Transaction::date))
                .toList();
    }

    @Override
    public void deleteById(Long id) {
        store.remove(id);
    }
}
