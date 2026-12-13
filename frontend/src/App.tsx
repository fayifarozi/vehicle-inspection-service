import { Navigate, Route, Routes } from 'react-router-dom'
import { Toaster } from 'sonner'
import { InspectionFormPage } from '@/pages/InspectionFormPage'

function App() {
  return (
    <>
      <Routes>
        <Route path="/inspections/new" element={<InspectionFormPage />} />
        <Route path="/inspections/:id" element={<InspectionFormPage />} />
        <Route path="*" element={<Navigate to="/inspections/new" replace />} />
      </Routes>
      <Toaster richColors position="top-right" />
    </>
  )
}

export default App
