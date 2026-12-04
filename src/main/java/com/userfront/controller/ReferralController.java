package com.userfront.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/referral")
public class ReferralController {

    @GetMapping
    public String referral() {
        return "referral";
    }

    // Stub: no email backend yet; extend here to persist or send the invitation.
    @PostMapping
    public String referralPost(@RequestParam("friendName") String friendName,
                               @RequestParam("friendEmail") String friendEmail,
                               RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("referralSuccess",
                "Thanks! Your referral to " + friendName + " (" + friendEmail + ") has been sent.");
        return "redirect:/userFront";
    }
}
