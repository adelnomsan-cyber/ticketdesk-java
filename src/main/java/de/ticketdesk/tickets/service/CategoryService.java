package de.ticketdesk.tickets.service;

import de.ticketdesk.audit.domain.AuditAction;
import de.ticketdesk.audit.service.AuditService;
import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.common.InvalidInputException;
import de.ticketdesk.common.ResourceNotFoundException;
import de.ticketdesk.tickets.domain.Category;
import de.ticketdesk.tickets.persistence.CategoryRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final AuditService audit;

    public CategoryService(CategoryRepository categories, AuditService audit) {
        this.categories = categories;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Category> all() {
        return categories.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<Category> active() {
        return categories.findByActiveTrueOrderByNameAsc();
    }

    @Transactional
    public Category create(AppUserDetails actor, String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Enter a category name.");
        }
        if (name.length() > 80) {
            throw new InvalidInputException("A category name may not exceed 80 characters.");
        }
        if (categories.existsByNameIgnoreCase(name.trim())) {
            throw new InvalidInputException("This category already exists.");
        }
        Category category = new Category(UUID.randomUUID(), name.trim(), true);
        categories.save(category);
        audit.record(actor.id(), null, AuditAction.CATEGORY_CREATED, null, category.getName());
        return category;
    }

    @Transactional
    public Category setActive(AppUserDetails actor, UUID id, boolean active) {
        Category category = categories.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Unknown category."));
        category.setActive(active);
        categories.save(category);
        audit.record(actor.id(), null, AuditAction.CATEGORY_STATUS_CHANGED,
            category.getName() + " " + !active, category.getName() + " " + active);
        return category;
    }
}
