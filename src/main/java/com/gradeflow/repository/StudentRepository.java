package com.gradeflow.repository;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.Student;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for student records.
 *
 * <p>Business logic depends only on this interface, never on JSON or files, so
 * the storage could be replaced (for example by a database) without changing
 * {@code StudentService} or any screen.</p>
 *
 * <p>Every mutating method is <strong>all-or-nothing</strong>: if it throws,
 * the stored data and the repository's in-memory view are both unchanged.</p>
 *
 * <p><strong>Roll numbers are never reused.</strong> The repository keeps a
 * persistent counter; once a roll number has been issued it is never issued
 * again, even after the student is deleted and the application restarts.</p>
 */
public interface StudentRepository {

    /** All students ordered by roll number. */
    List<Student> findAll();

    Optional<Student> findByRollNumber(int rollNumber);

    boolean existsByRollNumber(int rollNumber);

    int count();

    /** The roll number the next new student will receive. Does not reserve it. */
    int peekNextRollNumber();

    /**
     * Stores a new student. Fails if the roll number exists or was ever used before.
     *
     * @throws com.gradeflow.exception.DuplicateRollNumberException if the roll number is taken or retired
     */
    void insert(Student student) throws DataAccessException;

    /** Stores several new students in one write; either all are saved or none are. */
    void insertAll(List<Student> students) throws DataAccessException;

    /** Replaces an existing student (matched by roll number). */
    void update(Student student) throws DataAccessException, StudentNotFoundException;

    /** Deletes a student. Their roll number is retired, not freed. */
    Student delete(int rollNumber) throws DataAccessException, StudentNotFoundException;

    /**
     * Removes every student and stores {@code replacements} in a single write.
     * The roll-number counter keeps counting upwards.
     */
    void replaceAll(List<Student> replacements) throws DataAccessException;

    /** Copies the current data to a backup location and returns a description of where it went. */
    String createBackup(String reason) throws DataAccessException;

    /** Human-readable description of where the records are stored. */
    String describeLocation();
}
