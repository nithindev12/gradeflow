# GradeFlow — Semester Grade Management System

A Java Swing desktop application for recording semester marks, grading each subject with credits and grade points, calculating the SGPA, generating semester grade reports (preview, print and PDF), and analysing class performance. Built as an Object Oriented Programming in Java project. The desktop app runs entirely offline: no server, no cloud database, no login and no network access.

**Download the desktop app** (Windows and macOS, Java included): [Releases page](https://github.com/nithindev12/gradeflow/releases/latest).

There is also an optional **web version** (section 13): the same grading code behind a Spring Boot API, a React website, Clerk sign-in and a PostgreSQL database, hostable for free. See [DEPLOYMENT.md](DEPLOYMENT.md).

---

## 1. Project overview

GradeFlow started as a school marksheet program (four subjects, total, average and an aggregate grade). This version turns it into a **semester grade management system** configured for **SEM 3 A at M S Ramaiah Institute of Technology**, while keeping the original architecture: the same layered design, persistence, exports and tests, extended rather than rebuilt.

| School version | Semester version |
|---|---|
| Four subjects, each with a pass mark | Seven subjects, each with **credits** and maximum marks |
| One aggregate grade from the average | A **letter grade and grade point for every subject** |
| Average and percentage | **SGPA** = Σ(credits × grade point) ÷ Σ credits, plus percentage shown separately |
| Every mark required | A blank mark means **not entered yet**: the record is *Incomplete*, never zero |
| PASS/FAIL | PASS / FAIL / **INCOMPLETE**, with subject pass/fail kept separate from the overall result |
| Ranking by average | **SGPA leaderboard** with a documented tie rule; incomplete records are not ranked |

### Defaults (all editable in Settings)

| Setting | Default |
|---|---|
| Institution | M S Ramaiah Institute of Technology |
| Class / semester | SEM 3 A |
| Academic year | 2026-2027 |
| Subjects | 7, each out of 100 |
| Total credits | 21 |

| # | Subject | Credits |
|---|---|---|
| 1 | Laplace Transforms | 3 |
| 2 | Discrete Mathematical Structures | 3 |
| 3 | Digital Design and Computer Organization | 4 |
| 4 | Data Structures + Data Structures Lab | 4 |
| 5 | Object Oriented Programming + Object Oriented Programming Lab | 4 |
| 6 | Universal Human Values | 2 |
| 7 | Unix Shell Programming | 1 |

The two theory-plus-lab courses are **one subject each**, with one mark, one grade and one credit value, as listed.

## 2. Grading rules

### Default grading scale

Each subject is graded on its **own percentage** (marks ÷ that subject's maximum × 100), using the exact value.

| Grade | Subject percentage | Grade point |
|---|---|---|
| O | 90–100 | 10 |
| A+ | 80 to below 90 | 9 |
| A | 70 to below 80 | 8 |
| B+ | 60 to below 70 | 7 |
| B | 55 to below 60 | 6 |
| C | 50 to below 55 | 5 |
| D | 45 to below 50 | 4 |
| Pass | 40 to below 45 | 4 |
| F | below 40 | 0 |

> **Note:** this is GradeFlow's default, configurable scale. It is **not** presented as the official MSRIT regulation, and the lower bands in particular should be checked against the institution's current regulations. Labels, minimum percentages and grade points can all be changed in **Settings → Grading scale** (bands can be added or removed). The validator rejects overlapping bands (minimums must strictly decrease), grade points that increase for a lower grade, duplicate labels and values outside 1–10 points.

### SGPA

```
SGPA = Σ (Credits × Grade Point) ÷ Σ Credits
```

- Calculated in one place, `SgpaCalculator`, and stored as an **exact fraction** (`Sgpa`: weighted grade points over total credits). It is rounded only for display: two decimals, half-up.
- **Example:** grade points 9, 8, 10, 8, 9, 10, 10 with credits 3, 3, 4, 4, 4, 2, 1 give 27 + 24 + 40 + 32 + 36 + 20 + 10 = **189**; 189 ÷ 21 = **9.00**.
- If **any** subject has no mark, the SGPA is **Pending**. GradeFlow never divides by only the completed subjects' credits.
- A semester whose credits total zero is rejected by Settings, and the calculator returns *no SGPA* rather than dividing by zero. A 0-credit subject (e.g. an audit course) is allowed and does not change the SGPA.
- **Percentage** = total marks ÷ maximum total × 100. It is shown and labelled separately from the SGPA, and is also *Pending* while a mark is missing.

### Results

| Status | When |
|---|---|
| **INCOMPLETE** | At least one subject has no mark yet (regardless of other grades). |
| **FAIL** | All marks entered and at least one subject has grade **F**. A high SGPA never turns this into a pass. |
| **PASS** | All marks entered and every subject has a passing grade (40% or more by default). |

Example: O in six subjects and F in Universal Human Values gives SGPA 9.05 but result **FAIL**.

### Ranking (leaderboard tie policy)

- Only **complete** records are ranked, by **exact** SGPA, highest first. Incomplete records are listed separately as *Pending*.
- **Standard competition ranking:** equal SGPAs share a rank and the next rank is skipped (1, 2, 2, 4). Tied students are listed by roll number.
- Class average SGPA, highest and lowest SGPA use complete records only.

## 3. Features

- **Dashboard:** eight cards: total students, class average %, class average SGPA, highest SGPA (with name), lowest SGPA (with name), total credits, complete records and incomplete records. Also a letter-grade distribution, subject-wise averages, the top 5 of the SGPA leaderboard and recent activity.
- **Students:** a sortable table (roll number, name, date of birth, completed subjects, percentage, SGPA, result), with search by roll number or name and filters by SGPA range (as displayed) and by result (Pass / Fail / Incomplete). It also has a details panel with every subject's marks, grade, grade point and credits, plus edit, delete (confirmed), open marksheet, a right-click menu and CSV export. In narrow windows the filters wrap and optional columns hide.
- **Add / Edit Student:** for each subject the form shows its name (long names wrap), credits, maximum, the marks field, grade, grade point and status. A live summary shows completed subjects, total credits, total marks, percentage, weighted grade points, the SGPA (or *Incomplete*) and the result. Blank fields are allowed and stay blank.
- **Marksheets:** an A4 **SEMESTER GRADE REPORT**. It has student details, then a table (S.No, Subject, Max, Obtained, Credits, Grade, GP, C×GP) in which long subject names wrap. Below come summary tiles (total marks, percentage, total credits, weighted GP, SGPA), a PASS / FAIL / INCOMPLETE banner with the reason, and the grading scale with the SGPA formula. It also offers **Print**, **Export PDF** and **Export All**. Preview, print and PDF are drawn by the same `MarksheetLayout`.
- **Analytics:** average / highest / lowest SGPA, pass rate of complete records, letter-grade distribution, overall result distribution (pass, fail, incomplete), SGPA distribution, subject averages, and a subject statistics table (average, highest, lowest, top scorers, passed, failed, pending). It also shows the full SGPA leaderboard and the pending records.
- **Settings:** institution, class/semester and academic year; subjects (name, credits, maximum marks) with a live credit total; grading scale (label, minimum %, grade point, add/remove grades); data management (folder, backup, CSV, sample data, delete all). Changes that affect existing results open a confirmation that lists their effect before anything is saved.
- **CSV export:** per subject marks, grade and grade point, then completed subjects, total marks, maximum total, percentage, total credits, weighted grade points, SGPA, result, failed subjects, pending subjects and remarks. Missing marks are blank (never 0); totals and SGPA read *Pending*.

## 4. Architecture and package structure

```
src/main/java/com/gradeflow
├── Main.java                 entry point: logging, error handler, start UI on the EDT
├── AppContext.java           composition root: creates and wires every service once
├── config/                   AppSettings (defaults), GradingPolicy, GradeBand, AppPaths
├── model/                    Student, Subject, SubjectResult, AcademicResult, StudentResult, Sgpa,
│                             Marksheet, ResultsReport, ResultStatus, ActivityEntry, ActivityType
├── exception/                GradeFlowException and subclasses (incl. OutdatedDataException)
├── repository/               StudentRepository / SettingsRepository / ActivityRepository (interfaces)
│                             JsonStudentRepository, JsonSettingsRepository, JsonActivityRepository,
│                             JsonFileStore (atomic file writes), GsonFactory
├── service/                  GradingService (one subject), SgpaCalculator (SGPA),
│                             ResultCalculator (a student's semester result), StudentValidator,
│                             StudentService, SettingsService, SettingsValidator, MarksheetService,
│                             StatisticsService, ClassStatistics, SubjectStatistic, RankedResult,
│                             SgpaBand, SampleDataService, ActivityLog
├── export/                   Exporter<T>, CsvExportService, PdfExportService, MarksheetLayout,
│                             MarksheetCanvas, Graphics2DCanvas, PdfCanvas, PdfFonts, MarksheetPrintable
├── util/                     Formatters, TextUtils, LoggingConfig
└── ui/                       MainFrame, Sidebar, HeaderBar, StatusBar, Navigator, AppPage, PageId,
    │                         ExportController, PrintController, BackgroundTask, StartupLoader, ...
    ├── theme/                Theme, GradeFlowLaf
    ├── components/           Card, StatCard, AppButton, BadgeLabel, ChartPanel, BarChartPanel,
    │                         DonutChartPanel, RankingListPanel, MarksheetPreview, WrapLayout, ...
    ├── panels/               DashboardPanel, StudentTablePanel, StudentFormPanel, MarksheetPanel,
    │                         AnalyticsPanel, SettingsPanel, StudentTableModel, ...
    └── dialogs/              Dialogs
```

```
 ui  ──►  service  ──►  repository (interfaces)  ──►  JSON files
  │          │                 ▲
  │          └──► model/config │ implemented by Json*Repository
  └──► export (PDF/CSV/print) ─┘ uses model only
```

- **One source of truth for every number.** `GradingService` grades a subject, `SgpaCalculator` computes the SGPA, and `ResultCalculator` combines them into a semester result. The dashboard, table, form preview, marksheet, print, PDF and CSV all show those calculated values, and no screen recalculates them.
- No Swing class reads or writes files; pages call services, services call repository interfaces.
- Business logic is tested without opening any window.

## 5. OOP concepts demonstrated

| Concept | Where to look |
|---|---|
| **Encapsulation** | `Student`, `Subject` and `Sgpa` validate in their constructors, so invalid objects cannot exist. `getMarks()` is read-only. `JsonStudentRepository` hides its map and roll counter. |
| **Immutability** | `Student`, `Subject`, `AppSettings`, `GradingPolicy`, `Sgpa` and `Marksheet` never change. Editing creates new objects, so a failed save never leaves half-edited data. |
| **Abstraction** | `StudentRepository` declares *what* storage does; `MarksheetCanvas` declares five drawing operations without saying how. |
| **Polymorphism** | `MarksheetLayout.render(marksheet, canvas)` draws on a `Graphics2DCanvas` (preview/print) or a `PdfCanvas`. `ExportController` runs the same flow for any `Exporter<T>`. `MainFrame` calls `onShow()` / `confirmLeave()` on whichever `AppPage` is active. |
| **Inheritance** | `BarChartPanel` and `DonutChartPanel` *are* `ChartPanel`s (template method). `ResultBadgeRenderer` extends `BadgeTableCellRenderer`. `StudentTableModel` extends `ListTableModel<T>`. `OutdatedDataException` *is a* `DataLoadException`, which *is a* `GradeFlowException`. |
| **Composition** | `StudentResult` *has a* `Student` and an `AcademicResult`, which *has* `SubjectResult`s and an optional `Sgpa`. `ResultCalculator` *has a* `GradingService` and an `SgpaCalculator`. |
| **Single responsibility** | Grading one subject, computing the SGPA, deciding the overall result, and ranking are four separate classes, each tested on its own. |
| **Interfaces and generics** | `Exporter<T>`, `ListTableModel<T>` with `Column<T>`, `Comparable<Sgpa>`. |
| **Exception handling** | A checked hierarchy under `GradeFlowException`. Users see plain-language messages; technical causes go to the log. |
| **Observer pattern** | Services notify listeners after each successful change, and pages refresh themselves. |

## 6. Technology stack

| Purpose | Library | Version |
|---|---|---|
| Language | Java | 17+ |
| GUI | Swing + **FlatLaf** | 3.5.4 |
| JSON persistence | **Gson** | 2.13.1 |
| PDF export | **Apache PDFBox** | 3.0.5 |
| Tests | **JUnit 5** (Jupiter, params) | 5.11.4 |
| Build | Maven | 3.8+ |

No dependencies were added for the semester upgrade. Charts and icons are drawn with Java2D.

## 7. Build, test and run

Requirements: **JDK 17+** and **Maven 3.8+** (IntelliJ IDEA includes Maven). The first build needs internet access to download the libraries.

```bash
mvn clean test            # compile and run all unit tests (no window opens)
mvn compile exec:java     # run the application
mvn clean package         # build target/gradeflow-1.0.0-all.jar
java -jar target/gradeflow-1.0.0-all.jar
```

Use a separate data folder (handy for a demo): `-Dgradeflow.dataDir=./gradeflow-data`.

**IntelliJ IDEA:** *File → Open* → `pom.xml` → *Open as Project*, set the Project SDK **and** Module SDK to 17 or later, then run `com.gradeflow.Main`.

### Packaged apps (no Java needed) and publishing a new version

| Script | Builds |
|---|---|
| `packaging/build-windows.ps1` (on Windows) | `dist/GradeFlow-<version>-windows.zip`: `GradeFlow.exe` with its own Java runtime, plus the runnable jar |
| `packaging/build-macos.sh` (on a Mac) | `dist/GradeFlow-<version>-macos-<chip>.dmg`: `GradeFlow.app` with its own Java runtime |

To publish a version for everyone, use the GitHub Action instead (free for public repositories):

1. Set the new version in `pom.xml` (e.g. `<version>1.0.1</version>`), commit and push.
2. On GitHub: **Actions → Build desktop app → Run workflow**.
3. GitHub builds on Windows, an Apple-chip Mac and an Intel Mac, runs all tests, checks that each app starts, and creates or updates the release `v<version>` on the Releases page with all files, install notes and checksums. Untick *Publish* to only build and test.

The apps are not code-signed (that needs a paid certificate / Apple Developer account), so Windows and macOS each ask once before the first start; the release notes explain what to click.

## 8. Data files, persistence and upgrading

| File | Contents |
|---|---|
| `students.json` | all students (marks keyed by subject id), plus `nextRollNumber` |
| `settings.json` | institution, subjects with credits, grading scale with grade points (schema version 2) |
| `activity.json` | the last 50 recent-activity entries |
| `backups/` | timestamped copies made before upgrades, *Delete all*, *Sample data* (replace), *Backup*, or when a damaged file is found |
| `gradeflow.log.0` | technical log |

Location: `-Dgradeflow.dataDir`, else `GRADEFLOW_DATA_DIR`, else `%APPDATA%\GradeFlow` (Windows), `~/Library/Application Support/GradeFlow` (macOS) or `~/.local/share/gradeflow` (Linux).

- Saves are **atomic** (temporary file, then a single move). A damaged file is never overwritten silently.
- A blank mark is stored as *absent* from the record (never as 0), and stays blank after a restart.
- Roll numbers are never reused, even after deletion and restart.
- **Restore Defaults** in Settings only fills in the default configuration. It never deletes or changes student records.
- Changing subjects or the grading scale never deletes marks. A removed subject's marks stay in the record and count again if the subject is restored. A new subject is *Pending* for everyone. Lowering a maximum below a recorded mark is refused.

### Upgrading from the earlier school version

On start-up, GradeFlow detects a settings file from the earlier version (schema 1: no credits, no grade points):

1. It copies the old file to `backups/settings-before-upgrade-<timestamp>.json`.
2. It switches to the new semester defaults and saves them (schema 2). This happens once.
3. It explains what happened in a dialog, including where the backup is.
4. **`students.json` is not modified.** Old records keep their marks (for example `physics`, `english`) unchanged. Because those marks do not match the new subjects, the records show as **Incomplete** with SGPA **Pending**, and a second dialog explains this. Edit a student to enter the semester marks, or use Settings → *Sample Data* / *Delete All* to start fresh (both back up first).

A settings file that is damaged (rather than old) is backed up and left in place, and the defaults are used until settings are saved.

## 9. Sample data

**Dashboard → Load Sample Data** (when the class is empty) or **Settings → Sample Data** adds 15 demonstration records. Sample data is **never** inserted automatically, on first launch or any later launch, and is never mixed into existing records. Replacing existing records requires confirmation and makes a backup first.

The records use the names of 15 well-known technology figures (Satya Nadella, Sundar Pichai, Jensen Huang, Lisa Su, Tim Cook, Linus Torvalds, Grace Hopper, Ada Lovelace, Steve Wozniak, Margaret Hamilton, Fei-Fei Li, Demis Hassabis, Mark Zuckerberg, Sam Altman, Radia Perlman) purely as recognisable placeholders. **The records are fictional.** They do not imply that any of these people attended MSRIT or achieved these results, and each one carries the remark *"Sample record for demonstration only; not a real academic result."* The set has unique roll numbers, valid dates of birth, varied SGPAs (4.86 to 10.00), two failures, a tie (Grace Hopper and Margaret Hamilton at 9.48) and two incomplete records.

## 10. Tests

`mvn test` runs the JUnit 5 suite (no window opens). It covers:

- **Config defaults:** institution, class, year, the 7 subjects in order, credits 3/3/4/4/4/2/1, 21 credits, max 100, the default scale.
- **Grading boundaries:** 100/90 → O 10, 89/80 → A+ 9, 79/70 → A 8, 69/60 → B+ 7, 59/55 → B 6, 54/50 → C 5, 49/45 → D 4, 44/40 → Pass 4, 39/0 → F 0; percentages of non-100 maximums; pending is not zero.
- **SGPA:** the 189/21 = 9.00 example, credit weighting, half-up display, exact comparison, Pending when incomplete, no division by zero, high SGPA with an F is still FAIL.
- **Services and persistence:** validation (blank allowed, invalid marks rejected), create / edit / search / delete, roll numbers, restarts, settings validation and persistence, settings changes never deleting records, Restore Defaults, schema upgrade with backup, damaged files.
- **Statistics:** dashboard figures, leaderboard ties (1, 1, 3, 3), grade, SGPA and result distributions, subject statistics with pending.
- **Exports:** CSV columns and Pending values, CSV matching the marksheet for every student, PDF content (one A4 page each), layout fitting 10 subjects with long names on one page.
- **Integration:** an end-to-end workflow, the sample data set, the table model sorting Pending SGPAs last.

## 11. Using GradeFlow

- **Add a student:** *Add Student* (Ctrl+N). Enter name, date of birth (DD/MM/YYYY), optional remarks and any marks available, then *Save Student* (Ctrl+S). Leave a subject blank if its marks are not available yet.
- **Complete a record later:** *Students* → select → *Edit*, fill in the remaining marks.
- **Marksheet:** double-click a student or press Enter. *Print*, *Export PDF* or *Export All*.
- **Shortcuts:** Ctrl+1…6 switch pages (⌘ on macOS), Ctrl+N new student, Ctrl+S save, Esc cancel, Ctrl+P print.

## 12. Known limitations

- **Grading scale:** the default scale is configurable and not presented as an official regulation; confirm it against the current MSRIT regulations before formal use.
- **One semester at a time.** GradeFlow calculates SGPA for the configured semester; CGPA across semesters, supplementary exams, grace marks and internal/external splits are not modelled.
- **Whole-number marks** only, from 0 to each subject's maximum.
- **At most 10 subjects**, so that every grade report fits on one A4 page.
- **PDF fonts:** Arial, DejaVu Sans or Liberation Sans is embedded when installed; otherwise built-in Helvetica is used and characters it cannot draw appear as `?`.
- **Printing** needs an installed printer; otherwise use *Export PDF*.
- **Single user, single instance:** two copies open on the same data folder would overwrite each other's changes.

## 13. Web version (optional)

The same application is also available as a website, so it can be used from any browser and the data is kept in an online database. The desktop app is unchanged and still works offline.

| Folder | What it is |
|---|---|
| `server/` | Spring Boot REST API. It compiles this project's `src/main/java` (everything except the Swing `ui` package and `Main`), so grading, SGPA, statistics, validation and the PDF marksheet layout are **the same code** as the desktop app. Storage uses new `JdbcStudentRepository`, `JdbcSettingsRepository` and `JdbcActivityRepository` classes that implement the existing repository interfaces with SQL. |
| `web/` | React + TypeScript website (Vite) with the same pages: Dashboard, Students, Add Student, Marksheets, Analytics, Settings. |
| `Dockerfile`, `render.yaml` | Hosting the API on Render. |

- **Sign-in:** Clerk. Every API request carries a Clerk session token, which the server verifies with Clerk's public keys.
- **One class per teacher:** each signed-in user has a separate workspace (settings, students, marks, activity, backups).
- **Database:** PostgreSQL (e.g. Neon). Tables are created automatically; see `server/src/main/resources/schema.sql`.
- **Desktop ↔ web:** *Settings › Data* imports the desktop app's `students.json` / `settings.json`, and downloads the online data in the same format.
- **Tests:** `cd server && mvn test` runs the API tests (sign-in, isolation between teachers, validation, results, PDF/CSV, import) against an embedded database and a real PostgreSQL server.

Step-by-step free hosting (Clerk, Neon, Render, Vercel) and the keys you need: **[DEPLOYMENT.md](DEPLOYMENT.md)**.
