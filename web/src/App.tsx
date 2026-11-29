import { Link, Route, Routes } from 'react-router'
import { Layout } from './Layout'
import { Analytics } from './pages/Analytics'
import { Dashboard } from './pages/Dashboard'
import { Marksheets } from './pages/Marksheets'
import { Settings } from './pages/Settings'
import { StudentForm } from './pages/StudentForm'
import { Students } from './pages/Students'
import { EmptyState } from './ui'

export function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Dashboard />} />
        <Route path="students" element={<Students />} />
        <Route path="students/new" element={<StudentForm key="new" />} />
        <Route path="students/:roll/edit" element={<StudentForm key="edit" />} />
        <Route path="marksheets" element={<Marksheets />} />
        <Route path="marksheets/:roll" element={<Marksheets />} />
        <Route path="analytics" element={<Analytics />} />
        <Route path="settings" element={<Settings />} />
        <Route path="*" element={
          <div className="page"><EmptyState icon="search">This page does not exist. <Link to="/">Go to the dashboard</Link>.</EmptyState></div>
        } />
      </Route>
    </Routes>
  )
}
