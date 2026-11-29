package com.gradeflow.service;

/**
 * One bar of the SGPA distribution chart, e.g. "8\u20139" with the number of
 * students whose final SGPA is at least 8 and below 9 (the top band includes 10).
 */
public record SgpaBand(String label, int count) {
}
