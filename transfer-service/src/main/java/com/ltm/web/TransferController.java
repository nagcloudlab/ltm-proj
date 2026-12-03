package com.ltm.web;

import com.ltm.exception.AccountNotFoundException;
import com.ltm.exception.InsufficientBalanceException;
import com.ltm.model.TransferResult;
import com.ltm.service.UpiTransferService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TransferController {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(TransferController.class);

    private final UpiTransferService transferService;

    public TransferController(UpiTransferService transferService) {
        this.transferService = transferService;
    }

    /** Home page: transfer form. */
    @GetMapping("/")
    public String home(Model model) {
        if (!model.containsAttribute("transferForm")) {
            model.addAttribute("transferForm", new TransferForm());
        }
        return "home";
    }

    /** Submit transfer, then redirect to the status page (Post/Redirect/Get: refresh won't resubmit). */
    @PostMapping("/transfer")
    public String transfer(@Valid @ModelAttribute("transferForm") TransferForm form,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "home"; // show field errors on the form
        }
        try {
            TransferResult result = transferService.transfer(
                    form.getAmount(), form.getFromAccountNumber().trim(), form.getToAccountNumber().trim());
            redirectAttributes.addFlashAttribute("result", result);
        } catch (AccountNotFoundException | InsufficientBalanceException | IllegalArgumentException e) {
            logger.warn("Transfer rejected: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            redirectAttributes.addFlashAttribute("form", form);
        } catch (RuntimeException e) {
            logger.error("Transfer failed", e);
            redirectAttributes.addFlashAttribute("error", "Transfer failed due to a system error. Please try again.");
            redirectAttributes.addFlashAttribute("form", form);
        }
        return "redirect:/transfer/status";
    }

    /** Transfer status page: shows the outcome of the last submitted transfer. */
    @GetMapping("/transfer/status")
    public String status(Model model) {
        if (!model.containsAttribute("result") && !model.containsAttribute("error")) {
            return "redirect:/"; // opened directly / refreshed: nothing to show
        }
        return "status";
    }
}
