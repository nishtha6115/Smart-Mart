import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Generic Interface: GenericRepository<T, ID>
 *
 * Defines standard CRUD operations for any entity type along with
 * bounded-wildcard bulk helpers (? extends T and ? super T).
 *
 * Demonstrates:
 * - Generics & Bounded Wildcards (Java CHO #9)
 * - Abstraction using an Interface (OOPS CHO #7)
 *
 * @param <T>  The entity type
 * @param <ID> The entity's primary identifier type
 */
public interface GenericRepository<T, ID> {

    // Save or add an entity
    void save(T entity);

    // Find an entity by its identifier
    Optional<T> findById(ID id);

    // Retrieve all entities as a List
    List<T> findAll();

    // Update an existing entity
    boolean update(T entity);

    // Delete an entity by its identifier
    boolean deleteById(ID id);

    // Check if an entity exists by ID
    boolean existsById(ID id);

    /**
     * Upper-bounded wildcard (? extends T): saves all entities from any subtype collection.
     */
    default void saveAll(Iterable<? extends T> entities) {
        if (entities == null) {
            return;
        }
        for (T entity : entities) {
            if (entity != null) {
                save(entity);
            }
        }
    }

    /**
     * Lower-bounded wildcard (? super T): copies all stored entities into any supertype collection.
     */
    default int collectAllInto(Collection<? super T> destination) {
        if (destination == null) {
            return 0;
        }
        List<T> all = findAll();
        destination.addAll(all);
        return all.size();
    }
}
