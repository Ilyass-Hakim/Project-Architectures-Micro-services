package org.emsi.Credit_Service.web;

import org.emsi.Credit_Service.dto.TelegramLinkCodeDTO;
import org.emsi.Credit_Service.dto.TelegramLinkStatusDTO;
import org.emsi.Credit_Service.security.CustomerIdentityService;
import org.emsi.Credit_Service.service.TelegramLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/credits/telegram")
public class TelegramLinkRestController {

    private final TelegramLinkService linkService;
    private final CustomerIdentityService identityService;

    public TelegramLinkRestController(TelegramLinkService linkService, CustomerIdentityService identityService) {
        this.linkService = linkService;
        this.identityService = identityService;
    }

    @PostMapping("/link-code")
    @ResponseStatus(HttpStatus.CREATED)
    public TelegramLinkCodeDTO createLinkCode(JwtAuthenticationToken auth) {
        return linkService.createCode(identityService.customerId(auth.getToken()));
    }

    @GetMapping("/link")
    public TelegramLinkStatusDTO linkStatus(JwtAuthenticationToken auth) {
        return linkService.status(identityService.customerId(auth.getToken()));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(JwtAuthenticationToken auth) {
        linkService.unlink(identityService.customerId(auth.getToken()));
    }
}
