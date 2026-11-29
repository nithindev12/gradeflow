// JSON shapes returned by the GradeFlow API (server/src/main/java/com/gradeflow/server/api/ApiModels.java).
// A value that is "not entered yet" is null, never 0.

export type ResultStatus = 'PASS' | 'FAIL' | 'INCOMPLETE'

export interface Subject {
  id: string
  name: string
  shortName: string
  credits: number
  maxMarks: number
}

export interface GradeBand {
  label: string
  minPercentage: number
  gradePoint: number
}

export interface Settings {
  institutionName: string
  className: string
  academicYear: string
  subjects: Subject[]
  gradeBands: GradeBand[]
  failLabel: string
  totalCredits: number
  maxTotalMarks: number
  scale: string[]
}

export interface SettingsInput {
  institutionName: string
  className: string
  academicYear: string
  subjects: { id: string | null; name: string; credits: string; maxMarks: string }[]
  gradeBands: { label: string; minPercentage: string; gradePoint: string }[]
  failLabel: string
}

export interface SubjectResult {
  subjectId: string
  subjectName: string
  shortName: string
  credits: number
  maxMarks: number
  marks: number | null
  grade: string | null
  gradePoint: number | null
  weighted: number | null
  percentage: number | null
  status: ResultStatus
}

export interface Result {
  subjects: SubjectResult[]
  totalMarks: number
  maxTotalMarks: number
  totalCredits: number
  weightedGradePoints: number
  sgpa: string | null
  sgpaValue: number | null
  percentage: number | null
  percentageDisplay: string
  status: ResultStatus
  statusLabel: string
  complete: boolean
  completedSubjects: number
  subjectCount: number
  failedSubjects: string[]
  pendingSubjects: string[]
  reasons: string[]
  outcome: string
}

export interface StudentSummary {
  rollNumber: number
  name: string
  dateOfBirth: string
  remarks: string | null
  totalMarks: number
  maxTotalMarks: number
  percentage: number | null
  sgpa: string | null
  sgpaValue: number | null
  status: ResultStatus
  statusLabel: string
  complete: boolean
  completedSubjects: number
  subjectCount: number
}

export interface StudentDetail {
  rollNumber: number
  name: string
  dateOfBirth: string
  remarks: string | null
  marks: Record<string, number>
  result: Result
}

export interface StudentList {
  students: StudentSummary[]
  nextRollNumber: number
  total: number
}

export interface StudentInput {
  name: string
  dateOfBirth: string
  remarks: string
  marks: Record<string, string>
}

export interface Count {
  label: string
  count: number
}

export interface Ranked {
  rank: number
  rollNumber: number
  name: string
  sgpa: string
  sgpaValue: number
  percentage: number | null
}

export interface SgpaHighlight {
  sgpa: string
  names: string[]
}

export interface SubjectAverage {
  subjectId: string
  name: string
  shortName: string
  maxMarks: number
  averageMarks: number | null
  averagePercentage: number | null
  studentsWithMarks: number
}

export interface Activity {
  timestamp: string
  type: string
  message: string
}

export interface Dashboard {
  totalStudents: number
  nextRollNumber: number
  subjectCount: number
  totalCredits: number
  completeCount: number
  incompleteCount: number
  passedCount: number
  failedCount: number
  passPercentage: number
  classAverageSgpa: string | null
  classAveragePercentage: number | null
  highestSgpa: SgpaHighlight | null
  lowestSgpa: SgpaHighlight | null
  gradeDistribution: Count[]
  subjectAverages: SubjectAverage[]
  uniformMaxMarks: boolean
  leaderboard: Ranked[]
  activity: Activity[]
  sampleSize: number
}

export interface SubjectStatistic {
  subjectId: string
  name: string
  shortName: string
  credits: number
  maxMarks: number
  studentsWithMarks: number
  averageMarks: number | null
  averagePercentage: number | null
  highestMarks: number | null
  lowestMarks: number | null
  topScorers: string[]
  passedCount: number
  failedCount: number
  pendingCount: number
}

export interface Pending {
  rollNumber: number
  name: string
  completedSubjects: number
  subjectCount: number
  pendingSubjects: string[]
}

export interface Analytics {
  totalStudents: number
  completeCount: number
  passedCount: number
  failedCount: number
  passPercentage: number
  classAverageSgpa: string | null
  classAveragePercentage: number | null
  resultDistribution: Count[]
  sgpaDistribution: Count[]
  gradeDistribution: Count[]
  subjects: SubjectStatistic[]
  leaderboard: Ranked[]
  pending: Pending[]
}

export interface Marksheet {
  institutionName: string
  className: string
  academicYear: string
  issueDate: string
  rollNumber: number
  name: string
  dateOfBirth: string
  remarks: string | null
  result: Result
  scale: string[]
}

export interface Message {
  message: string
}

export interface ImportResult {
  message: string
  studentsImported: number
  settingsImported: boolean
  nextRollNumber: number
}
