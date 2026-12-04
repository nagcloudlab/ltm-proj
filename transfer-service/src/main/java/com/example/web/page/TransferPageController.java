package com.example.web.page;

import java.time.ZoneId;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.exception.ApiException;
import com.example.model.Transaction;
import com.example.service.TransferService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Server-side pages (Thymeleaf):
 *   GET  /          home page: balances and recent transfers
 *   GET  /transfer  transfer form
 *   POST /transfer  submit; success redirects to /history (Post/Redirect/Get)
 *   GET  /history   transfer history, paged, optional ?account= filter
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class TransferPageController {

    private static final int PAGE_SIZE = 10;

    private final TransferService transferService;

    @ModelAttribute("zone")
    ZoneId zone() {
        return ZoneId.systemDefault();
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("accounts", transferService.listAccounts());
        model.addAttribute("recent", transferService.history(null, PageRequest.of(0, 5)).getContent());
        model.addAttribute("activePage", "home");
        return "home";
    }

    @GetMapping("/transfer")
    public String transferForm(Model model) {
        if (!model.containsAttribute("transferForm")) {
            model.addAttribute("transferForm", new TransferForm());
        }
        return showForm(model);
    }

    @PostMapping("/transfer")
    public String submitTransfer(@Valid @ModelAttribute("transferForm") TransferForm form,
                                 BindingResult binding, Model model,
                                 HttpServletResponse response,
                                 RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            log.warn("Transfer form rejected: {} field error(s)", binding.getErrorCount());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return showForm(model);
        }
        try {
            Transaction tx = transferService.transfer(form.getFromAccount(), form.getToAccount(), form.getAmount());
            redirect.addFlashAttribute("success", "Transferred " + tx.getAmount() + " from "
                    + tx.getFromAccount() + " to " + tx.getToAccount() + ".");
            redirect.addFlashAttribute("highlight", tx.getTransactionId());
            return "redirect:/history";
        } catch (ApiException ex) {
            // Expected business errors (404, 422, 400): show them on the form, keep what the user typed.
            log.warn("Transfer form rejected: {} {}: {}", ex.getStatus().value(), ex.getErrorCode(), ex.getMessage());
            binding.reject(ex.getErrorCode(), ex.getMessage());
            response.setStatus(ex.getStatus().value());
            return showForm(model);
        }
    }

    @GetMapping("/history")
    public String history(@RequestParam(required = false) String account,
                          @RequestParam(defaultValue = "0") int page,
                          Model model) {
        String filter = account == null ? null : account.trim();
        Page<Transaction> result = transferService.history(filter, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        model.addAttribute("page", result);
        model.addAttribute("account", filter);
        model.addAttribute("activePage", "history");
        return "history";
    }

    private String showForm(Model model) {
        model.addAttribute("accounts", transferService.listAccounts());
        model.addAttribute("activePage", "transfer");
        return "transfer";
    }
}
