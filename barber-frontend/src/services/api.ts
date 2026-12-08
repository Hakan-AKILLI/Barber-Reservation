import axios from "axios";
import type { Barber, DayOfWeek } from "../types";

// Spring Boot uygulamamızın base URL'i
export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || "http://localhost:8080/api/v1",
  headers: {
    "Content-Type": "application/json",
  },
});

// Admin isteklerinde Authorization Header'ına JWT Token ekleyen interceptor
api.interceptors.request.use((config) => {
  const token = localStorage.getItem("adminToken");
  if (token) {
    // Eğer token tırnak işaretleriyle saklandıysa temizle
    const cleanToken = token.replace(/^"(.*)"$/, "$1");
    config.headers.Authorization = `Bearer ${cleanToken}`;
  }
  return config;
});
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (
      error.response?.status === 401 &&
      !error.config?.url?.includes("/auth/login")
    ) {
      localStorage.removeItem("adminToken");
      if (/^\/[^/]+\/admin(\/|$)/.test(window.location.pathname)) {
        const shopSlug = window.location.pathname.split("/")[1];
        window.location.replace(shopSlug ? `/${shopSlug}` : "/");
      }
    }
    return Promise.reject(error);
  },
);

export const extractApiErrorMessage = (
  error: unknown,
  fallback: string,
): string => {
  if (typeof error === "object" && error !== null && "response" in error) {
    const data = (error as { response?: { data?: unknown } }).response?.data;
    if (typeof data === "string" && data.trim()) return data;
    if (typeof data === "object" && data !== null && "message" in data) {
      const msg = (data as { message?: unknown }).message;
      if (typeof msg === "string" && msg.trim()) return msg;
    }
  }
  if (error instanceof Error && error.message) return error.message;
  return fallback;
};

// --- MÜŞTERİ METODLARI ---

// Müşterinin seçtiği tarih ve dükkana göre müsait saatleri getiren fonksiyon
export const getAvailableSlots = async (
  shopId: number,
  barberId: number,
  date: string,
) => {
  const response = await api.get(`/slots/available`, {
    params: { shopId, barberId, date },
  });
  return response.data;
};

export interface BookingPayload {
  timeSlotId: number;
  customerName: string;
  customerPhone: string;
  serviceType: string;
}

export const bookAppointment = async (payload: BookingPayload) => {
  const response = await api.post(`/appointments`, payload);
  return response.data;
};

// Slug değerine göre dükkan bilgilerini getiren fonksiyon
export const getShopBySlug = async (slug: string) => {
  const response = await api.get(`/shops/slug/${slug}`);
  return response.data;
};

// --- AUTH METODLARI ---

export interface LoginPayload {
  username: string;
  password: string;
}

export const adminLogin = async (payload: LoginPayload) => {
  const response = await api.post("/auth/login", payload);
  return response.data; // JWT Token döndürür
};

// --- ADMIN RANDEVU METODLARI ---

export interface Appointment {
  id: number;
  customerName: string;
  customerPhone: string;
  serviceType: string;
  status: "CONFIRMED" | "CANCELLED";
  cancellationCode?: string;
  barber?: Barber;
  timeSlot: {
    id: number;
    slotDate: string;
    startTime: string;
    endTime: string;
  };
}

// 1. Dükkan ID ve Tarihe göre randevuları çek
export const getAdminAppointments = async (
  shopId: number,
  date: string,
  barberId?: number,
): Promise<Appointment[]> => {
  const response = await api.get("/admin/appointments", {
    params: barberId ? { shopId, date, barberId } : { shopId, date },
  });
  return response.data;
};
// 2. Randevu durumunu güncelle (PATCH)
export const updateAppointmentStatus = async (
  appointmentId: number,
  shopId: number,
  status: string,
) => {
  const response = await api.patch(
    `/admin/appointments/${appointmentId}/status`,
    null,
    {
      params: { shopId, status },
    },
  );
  return response.data;
};

// --- ÇALIŞMA SAATLERİ (SLOT) METODLARI ---

export interface SingleSlotPayload {
  slotDate: string;
  startTime: string;
  endTime: string;
}

// 1. Tek Slot Oluştur (POST /api/v1/admin/slots)
export const createSingleSlot = async (
  shopId: number,
  barberId: number,
  payload: SingleSlotPayload,
) => {
  const response = await api.post(`/admin/slots`, payload, {
    params: { shopId, barberId },
  });
  return response.data;
};

export interface MultiSlotParams {
  date: string;
  start: string;
  end: string;
  duration: number;
}

export const generateMultipleSlots = async (
  shopId: number,
  barberId: number,
  params: MultiSlotParams,
) => {
  const response = await api.post(`/admin/generate`, null, {
    params: {
      shopId,
      barberId,
      date: params.date,
      start: params.start,
      end: params.end,
      duration: params.duration,
    },
  });
  return response.data;
};

export const generateAllBarbersSlots = async (
  shopId: number,
  startDate: string,
  endDate: string,
) => {
  const response = await api.post(`/admin/generate-all`, null, {
    params: { shopId, startDate, endDate },
  });
  return response.data;
};

// 3. Slot Silme Metodu (DELETE /api/v1/admin/slots/{id})
export const deleteSlot = async (slotId: number, shopId: number) => {
  await api.delete(`/admin/slots/${slotId}`, {
    params: { shopId },
  });
};
// 4.Randevu İptal (DELETE /api/v1/appointments/cancel/{cancellationCode})
export const cancelAppointment = async (cancellationCode: string) => {
  const response = await api.delete(
    `/appointments/cancel/${encodeURIComponent(cancellationCode)}`,
  );
  return response.data;
};
// --- AYARLAR VE GÜNCELLEME İÇİN YENİ TİPLER ---
export interface ShopUpdateRequest {
  name: string;
  phone: string;
  address: string;
}

export interface AdminSecurityUpdateRequest {
  username: string;
  currentPassword: string;
  newPassword: string;
}

// --- YENİ API FONKSİYONLARI ---

// 1. Dükkan Bilgilerini Güncelleme
export const updateShopDetails = async (
  shopId: number,
  data: ShopUpdateRequest,
) => {
  const response = await api.put(`/shops/${shopId}`, data);
  return response.data;
};

// 2. Dükkanı Açma / Kapatma (Status)
export const updateShopStatus = async (shopId: number, active: boolean) => {
  const response = await api.patch(`/shops/${shopId}/status`, { active });
  return response.data;
};

// 3. Yönetici Güvenlik Bilgilerini Güncelleme
export const updateAdminSecurity = async (
  adminId: number,
  data: AdminSecurityUpdateRequest,
) => {
  const response = await api.put(`/admin/${adminId}/security`, data);
  return response.data;
};
// Belirli bir tarihteki boş slotları silerek günü kapatma
export const closeDaySlots = async (
  shopId: number,
  date: string,
  barberId?: number,
) => {
  const response = await api.delete(`/admin/slots/by-date/${shopId}/${date}`, {
    params: barberId ? { barberId } : undefined,
  });
  return response.data;
};

// Müşteriyi Kara Listeye Ekleme
export const banCustomer = async (
  shopId: number,
  phone: string,
  reason: string = "Randevuya gelmedi",
) => {
  const response = await api.post("/admin/ban-customer", null, {
    params: { shopId, phone, reason },
  });
  return response.data;
};

// --- ADMIN PROFİL (/me) ---
export interface AdminProfile {
  id: number;
  username: string;
  shopId: number;
  shopName: string;
  shopSlug: string;
}

export const getCurrentAdmin = async (): Promise<AdminProfile> => {
  const response = await api.get("/auth/me");
  return response.data;
};

// --- ADMIN TAKVİM & SLOT SORGULARI ---
export const getAdminAppointmentsByRange = async (
  shopId: number,
  startDate: string,
  endDate: string,
  barberId?: number,
): Promise<Appointment[]> => {
  const response = await api.get("/admin/appointments/range", {
    params: barberId
      ? { shopId, startDate, endDate, barberId }
      : { shopId, startDate, endDate },
  });
  return response.data;
};

export const getAdminSlots = async (
  shopId: number,
  startDate: string,
  endDate?: string,
  barberId?: number,
) => {
  const params: Record<string, string | number> = { shopId, startDate };
  if (endDate) params.endDate = endDate;
  if (barberId) params.barberId = barberId;
  const response = await api.get("/admin/slots", { params });
  return response.data;
};

// --- KARA LİSTE (LİSTELEME + ENGEL KALDIRMA) ---
export interface BlacklistEntry {
  id: number;
  customerPhone: string;
  reason: string;
  bannedAt: string;
}

export const getBlacklist = async (
  shopId: number,
): Promise<BlacklistEntry[]> => {
  const response = await api.get("/admin/blacklist", {
    params: { shopId },
  });
  return response.data;
};

export const unbanCustomer = async (shopId: number, blacklistId: number) => {
  await api.delete(`/admin/blacklist/${blacklistId}`, {
    params: { shopId },
  });
};

// --- ÇALIŞAN (BARBER) METODLARI ---

export interface BarberPayload {
  name: string;
  phone?: string;
  specialty?: string;
  defaultStartTime?: string;
  defaultEndTime?: string;
  defaultSlotDuration?: number;
  dayOff?: DayOfWeek | null;
}

export interface BarberScheduleLeavePayload {
  defaultStartTime: string;
  defaultEndTime: string;
  defaultSlotDuration: number;
  dayOff?: DayOfWeek | null;
  leaveStartDate?: string | null;
  leaveEndDate?: string | null;
  cancelConflictingAppointments?: boolean;
}

export const getPublicBarbers = async (shopId: number): Promise<Barber[]> => {
  const response = await api.get(`/shops/${shopId}/barbers`);
  return response.data;
};

export const getAdminBarbers = async (shopId: number): Promise<Barber[]> => {
  const response = await api.get("/admin/barbers", {
    params: { shopId },
  });
  return response.data;
};

export const createBarber = async (
  shopId: number,
  payload: BarberPayload,
): Promise<Barber> => {
  const response = await api.post("/admin/barbers", payload, {
    params: { shopId },
  });
  return response.data;
};

export const updateBarber = async (
  shopId: number,
  barberId: number,
  payload: BarberPayload,
): Promise<Barber> => {
  const response = await api.put(`/admin/barbers/${barberId}`, payload, {
    params: { shopId },
  });
  return response.data;
};

export const updateBarberStatus = async (
  shopId: number,
  barberId: number,
  active: boolean,
): Promise<Barber> => {
  const response = await api.patch(
    `/admin/barbers/${barberId}/status`,
    { active },
    { params: { shopId } },
  );
  return response.data;
};

export const updateBarberSchedule = async (
  shopId: number,
  barberId: number,
  payload: BarberScheduleLeavePayload,
): Promise<Barber> => {
  const response = await api.put(
    `/admin/barbers/${barberId}/schedule`,
    payload,
    {
      params: { shopId },
    },
  );
  return response.data;
};

export const deleteBarber = async (shopId: number, barberId: number) => {
  const response = await api.delete(`/admin/barbers/${barberId}`, {
    params: { shopId },
  });
  return response.data;
};
