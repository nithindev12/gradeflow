package com.gradeflow.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests of the API through the real security, controllers, services and
 * SQL. Requests are signed in with test tokens for different Clerk users. The same
 * tests run against the embedded H2 database ({@link H2ApiTest}) and a real
 * PostgreSQL server ({@link PostgresApiTest}).
 */
@AutoConfigureMockMvc
abstract class ApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private static RequestPostProcessor as(String userId) {
        return jwt().jwt(token -> token.subject(userId));
    }

    private static String newUser() {
        return "user_" + UUID.randomUUID();
    }

    private JsonNode body(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String studentJson(String user, String name, boolean complete) throws Exception {
        JsonNode subjects = body(mvc.perform(get("/api/settings").with(as(user)))).get("subjects");
        StringBuilder marks = new StringBuilder("{");
        int count = complete ? subjects.size() : 3;
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                marks.append(',');
            }
            marks.append('"').append(subjects.get(i).get("id").asText()).append("\":\"").append(70 + i).append('"');
        }
        marks.append('}');
        return """
                {"name":"%s","dateOfBirth":"2005-08-14","remarks":"","marks":%s}""".formatted(name, marks);
    }

    @Test
    void healthIsPublicButDataNeedsSignIn() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
        mvc.perform(get("/api/students")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void newTeacherStartsWithDefaultSemesterSettings() throws Exception {
        mvc.perform(get("/api/settings").with(as(newUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.institutionName").value("M S Ramaiah Institute of Technology"))
                .andExpect(jsonPath("$.className").value("SEM 3 A"))
                .andExpect(jsonPath("$.subjects.length()").value(7))
                .andExpect(jsonPath("$.totalCredits").value(21));
    }

    @Test
    void addEditDeleteStudentWithResultsAndRollNumbersNeverReused() throws Exception {
        String user = newUser();
        JsonNode created = body(mvc.perform(post("/api/students").with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(studentJson(user, "Aarav Sharma", true)))
                .andExpect(status().isCreated()));
        assertThat(created.get("rollNumber").asInt()).isEqualTo(1);
        assertThat(created.get("dateOfBirth").asText()).isEqualTo("2005-08-14");
        assertThat(created.get("result").get("status").asText()).isEqualTo("PASS");
        assertThat(created.get("result").get("sgpa").asText()).matches("\\d+\\.\\d{2}");

        JsonNode partial = body(mvc.perform(post("/api/students").with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(studentJson(user, "Diya Patel", false)))
                .andExpect(status().isCreated()));
        assertThat(partial.get("rollNumber").asInt()).isEqualTo(2);
        assertThat(partial.get("result").get("status").asText()).isEqualTo("INCOMPLETE");
        assertThat(partial.get("result").get("sgpa").isNull()).isTrue();

        mvc.perform(get("/api/students").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students.length()").value(2))
                .andExpect(jsonPath("$.nextRollNumber").value(3));
        mvc.perform(get("/api/students").param("q", "diya").with(as(user)))
                .andExpect(jsonPath("$.students.length()").value(1))
                .andExpect(jsonPath("$.students[0].name").value("Diya Patel"));

        mvc.perform(put("/api/students/2").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(studentJson(user, "Diya Patel", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.status").value("PASS"));

        mvc.perform(delete("/api/students/2").with(as(user))).andExpect(status().isOk());
        mvc.perform(get("/api/students/2").with(as(user))).andExpect(status().isNotFound());

        JsonNode third = body(mvc.perform(post("/api/students").with(as(user))
                .contentType(MediaType.APPLICATION_JSON).content(studentJson(user, "Kabir Rao", true))));
        assertThat(third.get("rollNumber").asInt()).isEqualTo(3);
    }

    @Test
    void invalidInputReturnsFieldErrorsAndSavesNothing() throws Exception {
        String user = newUser();
        String subjectId = body(mvc.perform(get("/api/settings").with(as(user)))).get("subjects").get(0)
                .get("id").asText();
        mvc.perform(post("/api/students").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"A","dateOfBirth":"31/02/2005","marks":{"%s":"150"}}""".formatted(subjectId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.dateOfBirth").exists())
                .andExpect(jsonPath("$.fieldErrors['marks." + subjectId + "']").exists());
        mvc.perform(get("/api/students").with(as(user))).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void eachTeacherOnlySeesTheirOwnClass() throws Exception {
        String alice = newUser();
        String bob = newUser();
        mvc.perform(post("/api/students").with(as(alice)).contentType(MediaType.APPLICATION_JSON)
                .content(studentJson(alice, "Alice Student", true))).andExpect(status().isCreated());

        mvc.perform(get("/api/students").with(as(bob))).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/students/1").with(as(bob))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/students/1").with(as(bob))).andExpect(status().isNotFound());
        mvc.perform(get("/api/students").with(as(alice))).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void sampleDataDrivesDashboardAnalyticsMarksheetsAndExports() throws Exception {
        String user = newUser();
        mvc.perform(post("/api/data/sample").with(as(user))).andExpect(status().isOk());
        // Loading again without "replace" must not mix sample data into existing records
        mvc.perform(post("/api/data/sample").with(as(user))).andExpect(status().isConflict());

        JsonNode dashboard = body(mvc.perform(get("/api/dashboard").with(as(user))).andExpect(status().isOk()));
        assertThat(dashboard.get("totalStudents").asInt()).isGreaterThan(5);
        assertThat(dashboard.get("leaderboard").size()).isBetween(1, 5);
        assertThat(dashboard.get("gradeDistribution").size()).isGreaterThan(0);
        assertThat(dashboard.get("activity").get(0).get("message").asText()).contains("sample");

        JsonNode analytics = body(mvc.perform(get("/api/analytics").with(as(user))).andExpect(status().isOk()));
        assertThat(analytics.get("subjects").size()).isEqualTo(7);
        assertThat(analytics.get("resultDistribution").size()).isEqualTo(3);

        int roll = analytics.get("leaderboard").get(0).get("rollNumber").asInt();
        mvc.perform(get("/api/marksheets/" + roll).with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.institutionName").value("M S Ramaiah Institute of Technology"))
                .andExpect(jsonPath("$.result.subjects.length()").value(7));

        byte[] pdf = mvc.perform(get("/api/marksheets/" + roll + "/pdf").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        byte[] all = mvc.perform(get("/api/marksheets/pdf").with(as(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(all.length).isGreaterThan(pdf.length);

        String csv = mvc.perform(get("/api/export/results.csv").with(as(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv.lines().count()).isEqualTo(dashboard.get("totalStudents").asInt() + 1L);

        mvc.perform(delete("/api/data/students").with(as(user))).andExpect(status().isOk());
        mvc.perform(get("/api/students").with(as(user))).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void settingsAreValidatedAndCannotInvalidateRecordedMarks() throws Exception {
        String user = newUser();
        mvc.perform(post("/api/students").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                .content(studentJson(user, "Meera Iyer", true))).andExpect(status().isCreated());
        JsonNode settings = body(mvc.perform(get("/api/settings").with(as(user))));

        String lowered = settingsInput(settings, "50");
        mvc.perform(put("/api/settings").with(as(user)).contentType(MediaType.APPLICATION_JSON).content(lowered))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['subjects.0.maxMarks']").exists());

        String renamed = settingsInput(settings, "100").replace("SEM 3 A", "SEM 4 B");
        mvc.perform(post("/api/settings/impact").with(as(user)).contentType(MediaType.APPLICATION_JSON).content(renamed))
                .andExpect(status().isOk());
        mvc.perform(put("/api/settings").with(as(user)).contentType(MediaType.APPLICATION_JSON).content(renamed))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.className").value("SEM 4 B"));
        mvc.perform(get("/api/settings").with(as(user))).andExpect(jsonPath("$.className").value("SEM 4 B"));
        mvc.perform(post("/api/settings/restore-defaults").with(as(user)))
                .andExpect(jsonPath("$.className").value("SEM 3 A"));
    }

    @Test
    void desktopFilesCanBeImportedAndDownloadedAgain() throws Exception {
        String user = newUser();
        String students = """
                {"schemaVersion":1,"nextRollNumber":9,"students":[
                  {"rollNumber":4,"name":"Imported One","dateOfBirth":"2005-01-02","remarks":"",
                   "marks":{"laplace-transforms":88}},
                  {"rollNumber":7,"name":"Imported Two","dateOfBirth":"2004-11-30","remarks":"note",
                   "marks":{}}]}""";
        mvc.perform(multipart("/api/data/import")
                        .file(new MockMultipartFile("students", "students.json", "application/json",
                                students.getBytes(StandardCharsets.UTF_8)))
                        .with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentsImported").value(2))
                .andExpect(jsonPath("$.nextRollNumber").value(9));

        mvc.perform(get("/api/students/7").with(as(user))).andExpect(jsonPath("$.name").value("Imported Two"));
        JsonNode next = body(mvc.perform(post("/api/students").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                .content(studentJson(user, "Added Online", true))));
        assertThat(next.get("rollNumber").asInt()).isEqualTo(9);

        String exported = mvc.perform(get("/api/data/export/students.json").with(as(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(exported).contains("Imported One").contains("Added Online").contains("\"nextRollNumber\": 10");

        mvc.perform(multipart("/api/data/import")
                        .file(new MockMultipartFile("students", "students.json", "application/json",
                                "{ not json".getBytes(StandardCharsets.UTF_8)))
                        .with(as(user)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.studentsFile").exists());
        mvc.perform(get("/api/students").with(as(user))).andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void livePreviewCalculatesWithoutSaving() throws Exception {
        String user = newUser();
        JsonNode subjects = body(mvc.perform(get("/api/settings").with(as(user)))).get("subjects");
        String first = subjects.get(0).get("id").asText();
        mvc.perform(post("/api/students/preview").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marks\":{\"" + first + "\":\"95\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjects[0].grade").value("O"))
                .andExpect(jsonPath("$.subjects[0].gradePoint").value(10))
                .andExpect(jsonPath("$.status").value("INCOMPLETE"));
        mvc.perform(get("/api/students").with(as(user))).andExpect(jsonPath("$.total").value(0));
    }

    private String settingsInput(JsonNode settings, String firstSubjectMax) throws Exception {
        StringBuilder subjects = new StringBuilder("[");
        for (int i = 0; i < settings.get("subjects").size(); i++) {
            JsonNode s = settings.get("subjects").get(i);
            if (i > 0) {
                subjects.append(',');
            }
            subjects.append(json.writeValueAsString(java.util.Map.of(
                    "id", s.get("id").asText(), "name", s.get("name").asText(),
                    "credits", s.get("credits").asText(),
                    "maxMarks", i == 0 ? firstSubjectMax : s.get("maxMarks").asText())));
        }
        subjects.append(']');
        StringBuilder bands = new StringBuilder("[");
        for (int i = 0; i < settings.get("gradeBands").size(); i++) {
            JsonNode b = settings.get("gradeBands").get(i);
            if (i > 0) {
                bands.append(',');
            }
            bands.append(json.writeValueAsString(java.util.Map.of(
                    "label", b.get("label").asText(), "minPercentage", b.get("minPercentage").asText(),
                    "gradePoint", b.get("gradePoint").asText())));
        }
        bands.append(']');
        return """
                {"institutionName":%s,"className":%s,"academicYear":%s,"subjects":%s,"gradeBands":%s,"failLabel":%s}"""
                .formatted(json.writeValueAsString(settings.get("institutionName").asText()),
                        json.writeValueAsString(settings.get("className").asText()),
                        json.writeValueAsString(settings.get("academicYear").asText()),
                        subjects, bands, json.writeValueAsString(settings.get("failLabel").asText()));
    }
}
