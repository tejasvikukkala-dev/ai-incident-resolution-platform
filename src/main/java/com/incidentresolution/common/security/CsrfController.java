package com.incidentresolution.common.security;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class CsrfController {
    /** Keep the returned JSESSIONID cookie and submit this token on POST/PATCH requests. */
    @GetMapping("/api/v1/csrf")
    public Map<String,String> csrf(CsrfToken token) {return Map.of("token",token.getToken(),"headerName",token.getHeaderName());}
}
