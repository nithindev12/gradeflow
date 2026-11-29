import { SignIn } from '@clerk/react'
import { Icon } from '../ui'

const FEATURES = [
  'Record semester marks with credits for every subject',
  'Grades, grade points and SGPA calculated automatically',
  'Preview, print and download marksheets as PDF',
  'Class analytics, SGPA leaderboard and CSV export',
]

export function SignInPage() {
  return (
    <div className="signin">
      <section className="signin-intro">
        <div className="brand">
          <div className="brand-mark"><Icon name="cap" size={26} /></div>
          <div>
            <div className="brand-name">GradeFlow</div>
            <div className="brand-sub">Semester Grades</div>
          </div>
        </div>
        <h1>Semester grade management for your class</h1>
        <p>Sign in to open your class. Your records are saved online and only you can see them.</p>
        <ul>
          {FEATURES.map((f) => (
            <li key={f}><Icon name="checkCircle" size={18} />{f}</li>
          ))}
        </ul>
      </section>
      <section className="signin-form">
        <SignIn routing="hash" />
      </section>
    </div>
  )
}
