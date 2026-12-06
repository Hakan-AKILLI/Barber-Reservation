import { useState, useEffect, useMemo } from "react";
import { useParams } from "react-router-dom";
import {
  getAvailableSlots,
  getPublicBarbers,
  getShopBySlug,
} from "../../services/api";
import type { Barber, DayOfWeek, Shop, TimeSlot } from "../../types";

import AdminLoginModal from "../../components/modals/AdminLoginModal";
import CancelAppointmentModal from "../../components/modals/CancelAppointmentModal";
import BookingConfirmModal from "../../components/modals/BookingConfirmModal";

const JS_DAY_TO_ENUM: DayOfWeek[] = [
  "SUNDAY",
  "MONDAY",
  "TUESDAY",
  "WEDNESDAY",
  "THURSDAY",
  "FRIDAY",
  "SATURDAY",
];

const isBarberOnLeaveOnDate = (barber: Barber, dateStr: string): boolean => {
  const [year, month, day] = dateStr.split("-").map(Number);
  const dayEnum = JS_DAY_TO_ENUM[new Date(year, month - 1, day).getDay()];

  if (barber.dayOff && barber.dayOff === dayEnum) {
    return true;
  }
  if (barber.leaveStartDate && barber.leaveEndDate) {
    return dateStr >= barber.leaveStartDate && dateStr <= barber.leaveEndDate;
  }
  return false;
};

export default function BookingPage() {
  const { slug } = useParams<{ slug: string }>();
  const [shop, setShop] = useState<Shop | null>(null);
  const [shopError, setShopError] = useState(false);

  const [barbers, setBarbers] = useState<Barber[]>([]);
  const [selectedBarberId, setSelectedBarberId] = useState<number | null>(null);

  const daysList = useMemo(
    () =>
      Array.from({ length: 7 }, (_, i) => {
        const d = new Date();
        d.setDate(d.getDate() + i);
        const value = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(
          d.getDate(),
        ).padStart(2, "0")}`;

        let label: string;
        if (i === 0) {
          label = "Bugün";
        } else if (i === 1) {
          label = "Yarın";
        } else {
          const dayName = d.toLocaleDateString("tr-TR", { weekday: "long" });
          label = dayName.charAt(0).toUpperCase() + dayName.slice(1);
        }
        return { label, value, isToday: i === 0 };
      }),
    [],
  );

  const [selectedDateObj, setSelectedDateObj] = useState(daysList[0]);
  const [slots, setSlots] = useState<TimeSlot[]>([]);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);

  const [selectedSlot, setSelectedSlot] = useState<TimeSlot | null>(null);
  const [isCancelModalOpen, setIsCancelModalOpen] = useState(false);
  const [isLoginOpen, setIsLoginOpen] = useState(false);

  // 1. Dükkan ve aktif ustaları çek
  useEffect(() => {
    let isMounted = true;

    const fetchShopAndBarbers = async () => {
      if (!slug) return;
      try {
        const shopData: Shop = await getShopBySlug(slug);
        if (!isMounted) return;
        setShop(shopData);

        if (shopData.active) {
          const barbersData = await getPublicBarbers(shopData.id);
          if (isMounted) setBarbers(barbersData);
        }
      } catch {
        if (isMounted) setShopError(true);
      }
    };

    fetchShopAndBarbers();
    return () => {
      isMounted = false;
    };
  }, [slug]);

  // Seçili gün için etkin usta (izinli değilse seçili olan, izinliyse ilk müsait usta)
  const activeBarber = useMemo(() => {
    if (barbers.length === 0) return null;
    const picked = barbers.find(
      (b) =>
        b.id === selectedBarberId &&
        !isBarberOnLeaveOnDate(b, selectedDateObj.value),
    );
    if (picked) return picked;
    return (
      barbers.find((b) => !isBarberOnLeaveOnDate(b, selectedDateObj.value)) ??
      null
    );
  }, [barbers, selectedBarberId, selectedDateObj.value]);

  // 2. Seçili gün + seçili usta için boş saatleri çek
  useEffect(() => {
    if (!shop || !shop.active || !activeBarber) {
      return;
    }

    let isMounted = true;

    const fetchSlots = async () => {
      setLoadingSlots(true);
      try {
        const data: TimeSlot[] = await getAvailableSlots(
          shop.id,
          activeBarber.id,
          selectedDateObj.value,
        );

        let filteredSlots = data;
        if (selectedDateObj.isToday) {
          const now = new Date();
          const currentHour = now.getHours();
          const currentMinute = now.getMinutes();

          filteredSlots = data.filter((slot) => {
            const [slotHour, slotMinute] = slot.startTime
              .split(":")
              .map(Number);
            if (slotHour > currentHour) return true;
            if (slotHour === currentHour && slotMinute >= currentMinute)
              return true;
            return false;
          });
        }

        if (isMounted) setSlots(filteredSlots);
      } catch {
        if (isMounted) setSlots([]);
      } finally {
        if (isMounted) setLoadingSlots(false);
      }
    };

    fetchSlots();
    return () => {
      isMounted = false;
    };
  }, [shop, activeBarber, selectedDateObj, refreshKey]);

  const visibleSlots = activeBarber ? slots : [];

  if (shopError) {
    return (
      <div className="min-h-screen bg-[#F6F5EFFF] flex items-center justify-center">
        <h1 className="text-3xl font-black uppercase text-red-600">
          DÜKKAN BULUNAMADI
        </h1>
      </div>
    );
  }

  if (!shop) {
    return (
      <div className="min-h-screen bg-[#F6F5EFFF] flex items-center justify-center">
        <h1 className="text-2xl font-bold uppercase animate-pulse">
          DÜKKAN YÜKLENİYOR...
        </h1>
      </div>
    );
  }

  if (!shop.active) {
    return (
      <div className="min-h-screen bg-[#F6F5EFFF] text-gray-900 font-sans flex flex-col relative">
        <header className="flex justify-between items-center px-10 py-6 border-b-2 border-[#1A1A1A]">
          <div>
            <h1 className="text-3xl md:text-4xl font-black tracking-widest uppercase">
              {shop.name}
            </h1>
            {(shop.address || shop.phone) && (
              <p className="text-xs md:text-sm font-bold text-gray-600 mt-1">
                {[shop.address, shop.phone].filter(Boolean).join(" • ")}
              </p>
            )}
          </div>
          <div className="flex gap-4">
            <button
              onClick={() => setIsCancelModalOpen(true)}
              className="px-6 py-3 border-2 border-[#1A1A1A] font-black uppercase tracking-wider hover:bg-gray-100 transition cursor-pointer"
            >
              Randevu İptal
            </button>
            <button
              onClick={() => setIsLoginOpen(true)}
              className="px-6 py-3 bg-[#1A1A1A] text-white font-black uppercase tracking-wider border-2 border-[#1A1A1A] hover:bg-black transition cursor-pointer"
            >
              Berber Girişi
            </button>
          </div>
        </header>

        <main className="flex flex-1 items-center justify-center p-8">
          <div className="max-w-2xl w-full p-12 text-center bg-white border-4 border-[#1A1A1A] shadow-[8px_8px_0px_0px_rgba(26,26,26,1)] relative">
            <div className="absolute -top-5 left-1/2 -translate-x-1/2 bg-red-600 text-white px-6 py-2 font-black tracking-widest uppercase text-sm border-2 border-[#1A1A1A]">
              BİLGİLENDİRME
            </div>
            <h2 className="text-4xl md:text-5xl font-black tracking-tighter uppercase mb-6 text-[#1A1A1A] mt-6">
              DÜKKAN ŞU AN KAPALI
            </h2>
            <p className="text-gray-600 text-lg font-bold">
              İşletmemiz geçici olarak online randevu alımına kapalıdır. Lütfen
              daha sonra tekrar deneyiniz.
            </p>
          </div>
        </main>

        <AdminLoginModal
          isOpen={isLoginOpen}
          onClose={() => setIsLoginOpen(false)}
          slug={slug || ""}
        />
        <CancelAppointmentModal
          isOpen={isCancelModalOpen}
          onClose={() => setIsCancelModalOpen(false)}
          onSuccess={() => setRefreshKey((prev) => prev + 1)}
        />
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#F6F5EFFF] text-gray-900 font-sans flex flex-col relative">
      <header className="flex justify-between items-center px-10 py-6 border-b-2 border-[#1A1A1A] bg-[#F6F5EFFF] z-10">
        <div>
          <h1 className="text-3xl md:text-4xl font-black tracking-widest uppercase">
            {shop.name}
          </h1>
          {(shop.address || shop.phone) && (
            <p className="text-xs md:text-sm font-bold text-gray-600 mt-1">
              {[shop.address, shop.phone].filter(Boolean).join(" • ")}
            </p>
          )}
        </div>
        <div className="flex gap-4">
          <button
            onClick={() => setIsCancelModalOpen(true)}
            className="px-6 py-3 border-2 border-[#1A1A1A] font-black uppercase tracking-wider hover:bg-gray-100 transition cursor-pointer"
          >
            Randevu İptal
          </button>
          <button
            onClick={() => setIsLoginOpen(true)}
            className="px-6 py-3 bg-[#1A1A1A] text-white font-black uppercase tracking-wider border-2 border-[#1A1A1A] hover:bg-black transition cursor-pointer"
          >
            Berber Girişi
          </button>
        </div>
      </header>

      <main className="flex flex-1 overflow-hidden min-h-[calc(100vh-100px)]">
        {/* SOL İÇERİK ALANI */}
        <div className="flex-1 px-10 md:px-14 py-12 md:py-16 overflow-y-auto">
          <h2 className="text-6xl md:text-8xl font-black tracking-tighter uppercase mb-3 text-[#1A1A1A]">
            RANDEVUNU SEÇ
          </h2>
          <p className="text-gray-500 mb-10 text-xl font-medium">
            Bir gün, usta ve boş saat seç.
          </p>

          {/* 1. GÜN SEÇİMİ */}
          <div className="flex flex-wrap gap-4 mb-10">
            {daysList.map((day) => (
              <button
                key={day.value}
                onClick={() => setSelectedDateObj(day)}
                className={`px-8 py-4 text-base border-2 border-[#1A1A1A] font-black uppercase tracking-wider cursor-pointer transition-colors ${
                  selectedDateObj.value === day.value
                    ? "bg-[#1A1A1A] text-white"
                    : "bg-white text-[#1A1A1A] hover:bg-gray-200"
                }`}
              >
                {day.label}
              </button>
            ))}
          </div>

          {/* 2. USTA SEÇİMİ */}
          <div className="mb-10">
            <h3 className="text-sm font-black uppercase tracking-widest mb-4 text-[#1A1A1A]">
              USTA SEÇ
            </h3>
            {barbers.length === 0 ? (
              <p className="text-gray-500 font-bold text-sm">
                Aktif çalışan bulunmuyor.
              </p>
            ) : (
              <div className="flex flex-wrap gap-4">
                {barbers.map((barber) => {
                  const onLeave = isBarberOnLeaveOnDate(
                    barber,
                    selectedDateObj.value,
                  );
                  const isSelected = !onLeave && activeBarber?.id === barber.id;

                  return (
                    <button
                      key={barber.id}
                      type="button"
                      disabled={onLeave}
                      onClick={() => setSelectedBarberId(barber.id)}
                      title={
                        onLeave
                          ? `${barber.name} bu tarihte izinlidir`
                          : (barber.specialty ?? barber.name)
                      }
                      className={`px-8 py-3.5 text-base font-black uppercase tracking-wider transition-colors ${
                        onLeave
                          ? "border-2 border-dashed border-gray-300 bg-transparent text-gray-400 cursor-not-allowed"
                          : isSelected
                            ? "border-2 border-[#1A1A1A] bg-[#1A1A1A] text-white cursor-pointer"
                            : "border-2 border-[#1A1A1A] bg-white text-[#1A1A1A] hover:bg-gray-200 cursor-pointer"
                      }`}
                    >
                      {barber.name}
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* 3. RANDEVU SAATLERİ*/}
          <div className="bg-white border-2 border-[#1A1A1A] p-10 w-full max-w-5xl shadow-[8px_8px_0px_0px_rgba(26,26,26,0.1)]">
            <h3 className="text-2xl font-black uppercase tracking-widest mb-8 text-[#1A1A1A]">
              RANDEVU SAATLERİ
            </h3>

            {!activeBarber ? (
              <p className="text-gray-500 font-bold text-lg border-2 border-dashed border-gray-300 p-10 text-center">
                Bu tarihte müsait çalışan bulunmuyor. Lütfen başka bir gün
                seçin.
              </p>
            ) : loadingSlots ? (
              <p className="text-gray-500 font-bold text-xl animate-pulse">
                Saatler yükleniyor...
              </p>
            ) : visibleSlots.length === 0 ? (
              <p className="text-gray-500 font-bold text-lg border-2 border-dashed border-gray-300 p-10 text-center">
                {activeBarber.name} için bu tarihte uygun saat bulunmuyor.
              </p>
            ) : (
              <>
                {visibleSlots.every((slot) => slot.booked) && (
                  <p className="text-gray-500 font-bold text-sm mb-6 uppercase tracking-wider">
                    {activeBarber.name} için bu tarihteki tüm saatler dolu.
                  </p>
                )}
                <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-5">
                  {visibleSlots.map((slot) =>
                    slot.booked ? (
                      <button
                        key={slot.id}
                        type="button"
                        disabled
                        title="Bu saat dolu"
                        className="px-6 py-4 border-2 border-[#1A1A1A] bg-[#1A1A1A] text-white text-center font-black text-xl cursor-not-allowed"
                      >
                        {slot.startTime.slice(0, 5)}
                      </button>
                    ) : (
                      <button
                        key={slot.id}
                        type="button"
                        onClick={() => setSelectedSlot(slot)}
                        className="px-6 py-4 border-2 border-[#1A1A1A] text-center font-black text-xl hover:bg-[#DDD9C8] cursor-pointer transition-colors"
                      >
                        {slot.startTime.slice(0, 5)}
                      </button>
                    ),
                  )}
                </div>
              </>
            )}
          </div>
        </div>

        {/* SAĞ SÜTUN - FOTOĞRAF ALANI */}
        <div className="hidden lg:flex w-[35%] border-l-2 border-[#1A1A1A] relative overflow-hidden bg-[#EBE9E1]">
          <img
            src="/barber.jpeg"
            alt="Berber Dükkanı"
            className="w-full h-full object-cover"
          />
          <div className="absolute inset-0 bg-black/20 flex items-end p-8">
            <span className="text-white font-black text-3xl uppercase tracking-widest drop-shadow-lg">
              {shop.name}
            </span>
          </div>
        </div>
      </main>

      <AdminLoginModal
        isOpen={isLoginOpen}
        onClose={() => setIsLoginOpen(false)}
        slug={slug || ""}
      />
      <CancelAppointmentModal
        isOpen={isCancelModalOpen}
        onClose={() => setIsCancelModalOpen(false)}
        onSuccess={() => setRefreshKey((prev) => prev + 1)}
      />
      <BookingConfirmModal
        isOpen={!!selectedSlot}
        onClose={() => setSelectedSlot(null)}
        selectedSlot={selectedSlot}
        onSuccess={() => setRefreshKey((prev) => prev + 1)}
      />
    </div>
  );
}
