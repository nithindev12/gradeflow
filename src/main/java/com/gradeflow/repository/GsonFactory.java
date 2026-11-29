package com.gradeflow.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** Single place that configures Gson for every repository. */
final class GsonFactory {

    private GsonFactory() {
    }

    static Gson create() {
        return new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create();
    }
}
