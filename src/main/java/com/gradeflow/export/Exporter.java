package com.gradeflow.export;

import com.gradeflow.exception.ExportException;

import java.nio.file.Path;

/**
 * Something that can write data of type {@code T} to a file.
 *
 * <p>The UI's export flow (choose a file, run in the background, report the
 * outcome) is written once against this interface and works unchanged for the
 * PDF and CSV exporters. That is polymorphism doing real work: the screen calls
 * {@code exporter.export(...)} without knowing which format it is producing.</p>
 *
 * @param <T> the data being exported
 */
public interface Exporter<T> {

    /** Short description shown in the file chooser, e.g. "PDF document". */
    String getFormatDescription();

    /** File extension without the dot, e.g. "pdf". */
    String getFileExtension();

    /**
     * Writes {@code data} to {@code destination}, replacing any existing file.
     * If the export fails, an existing file at {@code destination} is left untouched.
     */
    void export(T data, Path destination) throws ExportException;
}
