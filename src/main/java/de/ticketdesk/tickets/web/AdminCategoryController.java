package de.ticketdesk.tickets.web;

import de.ticketdesk.auth.AppUserDetails;
import de.ticketdesk.tickets.domain.Category;
import de.ticketdesk.tickets.service.CategoryService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/admin/categories")
    public String categories(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new CategoryForm());
        }
        model.addAttribute("categories", categoryService.all());
        return "admin/categories";
    }

    @PostMapping("/admin/categories")
    public String create(@AuthenticationPrincipal AppUserDetails actor,
                         @Valid @ModelAttribute("form") CategoryForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return categories(model);
        }
        Category category = categoryService.create(actor, form.getName());
        redirectAttributes.addFlashAttribute("message", "Category " + category.getName() + " created.");
        return "redirect:/admin/categories";
    }

    @PostMapping("/admin/categories/{id}/status")
    public String changeStatus(@AuthenticationPrincipal AppUserDetails actor, @PathVariable UUID id,
                               @RequestParam("active") boolean active, RedirectAttributes redirectAttributes) {
        Category category = categoryService.setActive(actor, id, active);
        redirectAttributes.addFlashAttribute("message",
            "Category " + category.getName() + (active ? " activated." : " deactivated."));
        return "redirect:/admin/categories";
    }
}
