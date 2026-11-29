package com.gradeflow.server.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.gradeflow.model.Student;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes students in exactly the desktop app's {@code students.json} format, so
 * online backups and "download my data" files can be opened by the desktop app.
 */
public final class StudentsJson {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private StudentsJson() {
    }

    public static String write(List<Student> students, int nextRollNumber) {
        StudentFile file = new StudentFile();
        file.schemaVersion = 1;
        file.nextRollNumber = nextRollNumber;
        file.students = new ArrayList<>();
        for (Student student : students) {
            StudentRecord record = new StudentRecord();
            record.rollNumber = student.getRollNumber();
            record.name = student.getName();
            record.dateOfBirth = student.getDateOfBirth().toString();
            record.remarks = student.getRemarks();
            record.marks = new LinkedHashMap<>(student.getMarks());
            file.students.add(record);
        }
        return GSON.toJson(file);
    }

    @SuppressWarnings("unused") // fields are read by Gson
    private static final class StudentFile {
        int schemaVersion;
        int nextRollNumber;
        List<StudentRecord> students;
    }

    @SuppressWarnings("unused")
    private static final class StudentRecord {
        int rollNumber;
        String name;
        String dateOfBirth;
        String remarks;
        Map<String, Integer> marks;
    }
}
