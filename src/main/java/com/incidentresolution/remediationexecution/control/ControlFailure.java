package com.incidentresolution.remediationexecution.control;
/** Only stable codes may leave the provider. Never expose client exception bodies or credentials. */
public class ControlFailure extends RuntimeException {
    public ControlFailure(String code){super(code);}
}
