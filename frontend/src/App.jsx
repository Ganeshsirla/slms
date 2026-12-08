import { Route, Routes } from 'react-router-dom';
import PublicLayout from './components/PublicLayout.jsx';
import Layout from './components/Layout.jsx';
import ProtectedRoute from './auth/ProtectedRoute.jsx';
import Catalogue from './pages/Catalogue.jsx';
import BookDetail from './pages/BookDetail.jsx';
import Login from './pages/Login.jsx';
import Register from './pages/Register.jsx';
import NotFound from './pages/NotFound.jsx';
import Forbidden from './pages/Forbidden.jsx';
import Notifications from './pages/Notifications.jsx';
import StudentDashboard from './pages/student/StudentDashboard.jsx';
import MyLoans from './pages/student/MyLoans.jsx';
import MyReservations from './pages/student/MyReservations.jsx';
import MyFines from './pages/student/MyFines.jsx';
import Recommendations from './pages/student/Recommendations.jsx';
import StaffDashboard from './pages/staff/StaffDashboard.jsx';
import Circulation from './pages/staff/Circulation.jsx';
import ManageBooks from './pages/staff/ManageBooks.jsx';
import Members from './pages/staff/Members.jsx';
import FinesAdmin from './pages/staff/FinesAdmin.jsx';
import Reports from './pages/staff/Reports.jsx';
import Admin from './pages/staff/Admin.jsx';

const STAFF = ['LIBRARIAN', 'ADMIN'];

export default function App() {
  return (
    <Routes>
      <Route element={<PublicLayout />}>
        <Route index element={<Catalogue />} />
        <Route path="books/:id" element={<BookDetail />} />
      </Route>

      <Route path="login" element={<Login />} />
      <Route path="register" element={<Register />} />
      <Route path="forbidden" element={<Forbidden />} />

      <Route
        element={
          <ProtectedRoute>
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="notifications" element={<Notifications />} />

        <Route
          path="me"
          element={
            <ProtectedRoute roles={['STUDENT']}>
              <StudentDashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="me/loans"
          element={
            <ProtectedRoute roles={['STUDENT']}>
              <MyLoans />
            </ProtectedRoute>
          }
        />
        <Route
          path="me/reservations"
          element={
            <ProtectedRoute roles={['STUDENT']}>
              <MyReservations />
            </ProtectedRoute>
          }
        />
        <Route
          path="me/fines"
          element={
            <ProtectedRoute roles={['STUDENT']}>
              <MyFines />
            </ProtectedRoute>
          }
        />
        <Route
          path="me/recommendations"
          element={
            <ProtectedRoute roles={['STUDENT']}>
              <Recommendations />
            </ProtectedRoute>
          }
        />

        <Route
          path="staff"
          element={
            <ProtectedRoute roles={STAFF}>
              <StaffDashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="staff/circulation"
          element={
            <ProtectedRoute roles={STAFF}>
              <Circulation />
            </ProtectedRoute>
          }
        />
        <Route
          path="staff/books"
          element={
            <ProtectedRoute roles={STAFF}>
              <ManageBooks />
            </ProtectedRoute>
          }
        />
        <Route
          path="staff/members"
          element={
            <ProtectedRoute roles={STAFF}>
              <Members />
            </ProtectedRoute>
          }
        />
        <Route
          path="staff/fines"
          element={
            <ProtectedRoute roles={STAFF}>
              <FinesAdmin />
            </ProtectedRoute>
          }
        />
        <Route
          path="staff/reports"
          element={
            <ProtectedRoute roles={STAFF}>
              <Reports />
            </ProtectedRoute>
          }
        />
        <Route
          path="staff/admin"
          element={
            <ProtectedRoute roles={['ADMIN']}>
              <Admin />
            </ProtectedRoute>
          }
        />
      </Route>

      <Route path="*" element={<NotFound />} />
    </Routes>
  );
}
