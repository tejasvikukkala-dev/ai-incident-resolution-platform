package com.incidentresolution.remediationexecution.service;
/** Monitoring providers are read-only; a failed check never falls back to an artificial pass. */
public interface VerificationProvider extends VerificationService {}
