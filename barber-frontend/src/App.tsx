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
  const defaultShopSlug = import.meta.env.VITE_DEFAULT_SHOP_SLUG?.trim();

  return (
    <Routes>
      {/* Kök adres varsayılan dükkan tanımlıysa oraya yönlenir, yoksa açılış ekranı gösterir */}
      <Route
        path="/"
        element={
          defaultShopSlug ? (
            <Navigate to={`/${defaultShopSlug}`} replace />
          ) : (
            <div className="min-h-dvh bg-[#F6F5EFFF] flex items-center justify-center p-6">
              <div className="max-w-lg w-full bg-white border-4 border-[#1A1A1A] p-6 sm:p-10 text-center shadow-[6px_6px_0px_0px_rgba(26,26,26,1)]">
                <h1 className="text-2xl sm:text-3xl font-black uppercase tracking-tighter text-[#1A1A1A] mb-3">
                  BERBER RANDEVU SİSTEMİ
                </h1>
                <p className="text-gray-600 font-bold text-sm sm:text-base">
                  Randevu almak için berberinizin paylaştığı özel bağlantıyı
                  kullanın.
                </p>
              </div>
            </div>
          )
        }
      />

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
