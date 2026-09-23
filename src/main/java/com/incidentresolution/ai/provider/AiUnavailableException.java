package com.incidentresolution.ai.provider;
/** Deliberately sanitized: never include HTTP response bodies or operational prompts. */
public class AiUnavailableException extends com.incidentresolution.common.error.DomainException {
    public AiUnavailableException(String message){super(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,message);}
}
