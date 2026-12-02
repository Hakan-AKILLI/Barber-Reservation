import { Routes, Route, Navigate } from "react-router-dom";
import BookingPage from "./pages/customer/BookingPage";
import AdminLayout from "./pages/admin/AdminLayout";
import AdminDashboard from "./pages/admin/AdminDashboard";
import AdminWorkingHours from "./pages/admin/AdminWorkingHours";
import AdminCalendar from "./pages/admin/AdminCalendar";
import AdminSettings from "./pages/admin/AdminSettings";
import BlacklistPage from "./pages/admin/BlacklistPage";
import AdminBarbers from "./pages/admin/AdminBarbers";

export default function App() {
  return (
    <Routes>
      {/* Kök adres varsayılan dükkana yönlenir */}
      <Route path="/" element={<Navigate to="/Admin-Shop" replace />} />

      {/* Müşteri Randevu Sayfası */}
      <Route path="/:slug" element={<BookingPage />} />

      {/* Berber Yönetim Paneli */}
      <Route path="/:slug/admin" element={<AdminLayout />}>
        <Route index element={<AdminDashboard />} />
        <Route path="working-hours" element={<AdminWorkingHours />} />
        <Route path="calendar" element={<AdminCalendar />} />
        <Route path="blacklist" element={<BlacklistPage />} />
        <Route path="settings" element={<AdminSettings />} />
        <Route path="barbers" element={<AdminBarbers />} />
      </Route>

      {/* 404 */}
      <Route
        path="*"
        element={
          <div className="min-h-screen bg-[#F6F5EFFF] flex items-center justify-center p-6">
            <h1 className="text-3xl font-black uppercase text-[#1A1A1A]">
              404 — SAYFA BULUNAMADI
            </h1>
          </div>
        }
      />
    </Routes>
  );
}
