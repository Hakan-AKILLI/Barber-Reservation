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
      setShop(null);
      setShopError(false);
      setBarbers([]);
      setSelectedBarberId(null);
      setSlots([]);
      setSelectedSlot(null);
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

  useEffect(() => {
    document.title = shop
      ? `${shop.name} — Randevu`
      : "Berber Randevu Sistemi";
    return () => {
      document.title = "Berber Randevu Sistemi";
    };
  }, [shop]);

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
      <div className="min-h-dvh bg-[#F6F5EFFF] flex items-center justify-center p-6 text-center">
        <h1 className="text-2xl sm:text-3xl font-black uppercase text-red-600">
          DÜKKAN BULUNAMADI
        </h1>
      </div>
    );
  }

  if (!shop) {
    return (
      <div className="min-h-dvh bg-[#F6F5EFFF] flex items-center justify-center p-6 text-center">
        <h1 className="text-xl sm:text-2xl font-bold uppercase animate-pulse">
          DÜKKAN YÜKLENİYOR...
        </h1>
      </div>
    );
  }

  if (!shop.active) {
    return (
      <div className="min-h-dvh bg-[#F6F5EFFF] text-gray-900 font-sans flex flex-col relative">
        <header className="flex flex-col sm:flex-row sm:justify-between sm:items-center gap-4 px-4 sm:px-6 lg:px-10 py-4 sm:py-6 border-b-2 border-[#1A1A1A] bg-[#F6F5EFFF] z-10">
          <div className="min-w-0">
            <h1 className="text-2xl sm:text-3xl md:text-4xl font-black tracking-wider sm:tracking-widest uppercase break-words">
              {shop.name}
            </h1>
            {(shop.address || shop.phone) && (
              <p className="text-xs md:text-sm font-bold text-gray-600 mt-1 break-words">
                {[shop.address, shop.phone].filter(Boolean).join(" • ")}
              </p>
            )}
          </div>
          <div className="flex gap-2 sm:gap-4 w-full sm:w-auto shrink-0">
            <button
              onClick={() => setIsCancelModalOpen(true)}
              className="flex-1 sm:flex-none px-3 sm:px-6 py-2.5 sm:py-3 text-xs sm:text-base border-2 border-[#1A1A1A] font-black uppercase tracking-wider hover:bg-gray-100 transition cursor-pointer whitespace-nowrap"
            >
              Randevu İptal
            </button>
            <button
              onClick={() => setIsLoginOpen(true)}
              className="flex-1 sm:flex-none px-3 sm:px-6 py-2.5 sm:py-3 text-xs sm:text-base bg-[#1A1A1A] text-white font-black uppercase tracking-wider border-2 border-[#1A1A1A] hover:bg-black transition cursor-pointer whitespace-nowrap"
            >
              Berber Girişi
            </button>
          </div>
        </header>

        <main className="flex flex-1 items-center justify-center p-4 sm:p-8">
          <div className="max-w-2xl w-full p-6 sm:p-12 text-center bg-white border-4 border-[#1A1A1A] shadow-[4px_4px_0px_0px_rgba(26,26,26,1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,1)] relative">
            <div className="absolute -top-5 left-1/2 -translate-x-1/2 bg-red-600 text-white px-4 sm:px-6 py-1.5 sm:py-2 font-black tracking-widest uppercase text-xs sm:text-sm border-2 border-[#1A1A1A] whitespace-nowrap">
              BİLGİLENDİRME
            </div>
            <h2 className="text-2xl sm:text-4xl md:text-5xl font-black tracking-tighter uppercase mb-4 sm:mb-6 text-[#1A1A1A] mt-4 sm:mt-6">
              DÜKKAN ŞU AN KAPALI
            </h2>
            <p className="text-gray-600 text-sm sm:text-lg font-bold">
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
    <div className="min-h-dvh bg-[#F6F5EFFF] text-gray-900 font-sans flex flex-col relative">
      <header className="flex flex-col sm:flex-row sm:justify-between sm:items-center gap-4 px-4 sm:px-6 lg:px-10 py-4 sm:py-6 border-b-2 border-[#1A1A1A] bg-[#F6F5EFFF] z-10">
        <div className="min-w-0">
          <h1 className="text-2xl sm:text-3xl md:text-4xl font-black tracking-wider sm:tracking-widest uppercase break-words">
            {shop.name}
          </h1>
          {(shop.address || shop.phone) && (
            <p className="text-xs md:text-sm font-bold text-gray-600 mt-1 break-words">
              {[shop.address, shop.phone].filter(Boolean).join(" • ")}
            </p>
          )}
        </div>
        <div className="flex gap-2 sm:gap-4 w-full sm:w-auto shrink-0">
          <button
            onClick={() => setIsCancelModalOpen(true)}
            className="flex-1 sm:flex-none px-3 sm:px-6 py-2.5 sm:py-3 text-xs sm:text-base border-2 border-[#1A1A1A] font-black uppercase tracking-wider hover:bg-gray-100 transition cursor-pointer whitespace-nowrap"
          >
            Randevu İptal
          </button>
          <button
            onClick={() => setIsLoginOpen(true)}
            className="flex-1 sm:flex-none px-3 sm:px-6 py-2.5 sm:py-3 text-xs sm:text-base bg-[#1A1A1A] text-white font-black uppercase tracking-wider border-2 border-[#1A1A1A] hover:bg-black transition cursor-pointer whitespace-nowrap"
          >
            Berber Girişi
          </button>
        </div>
      </header>

      <main className="flex flex-1 lg:overflow-hidden lg:min-h-[calc(100dvh-100px)]">
        {/* SOL İÇERİK ALANI */}
        <div className="flex-1 min-w-0 px-4 sm:px-8 md:px-14 py-6 sm:py-10 md:py-16 lg:overflow-y-auto">
          <h2 className="text-4xl sm:text-6xl md:text-8xl font-black tracking-tighter uppercase mb-2 sm:mb-3 text-[#1A1A1A] leading-none">
            RANDEVUNU SEÇ
          </h2>
          <p className="text-gray-500 mb-6 sm:mb-10 text-base sm:text-xl font-medium">
            Bir gün, usta ve boş saat seç.
          </p>

          {/* 1. GÜN SEÇİMİ */}
          <div className="flex flex-wrap gap-2.5 sm:gap-4 mb-6 sm:mb-10">
            {daysList.map((day) => (
              <button
                key={day.value}
                onClick={() => setSelectedDateObj(day)}
                className={`px-4 sm:px-8 py-2.5 sm:py-4 text-sm sm:text-base border-2 border-[#1A1A1A] font-black uppercase tracking-wider cursor-pointer transition-colors ${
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
          <div className="mb-6 sm:mb-10">
            <h3 className="text-sm font-black uppercase tracking-widest mb-3 sm:mb-4 text-[#1A1A1A]">
              USTA SEÇ
            </h3>
            {barbers.length === 0 ? (
              <p className="text-gray-500 font-bold text-sm">
                Aktif çalışan bulunmuyor.
              </p>
            ) : (
              <div className="flex flex-wrap gap-2.5 sm:gap-4">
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
                      className={`px-4 sm:px-8 py-2.5 sm:py-3.5 text-sm sm:text-base font-black uppercase tracking-wider transition-colors ${
                        onLeave
                          ? "border-2 border-dashed border-gray-300 bg-transparent text-gray-400 cursor-not-allowed"
                          : isSelected
                            ? "border-2 border-[#1A1A1A] bg-[#1A1A1A] text-white cursor-pointer"
                            : "border-2 border-[#1A1A1A] bg-white text-[#1A1A1A] hover:bg-gray-200 cursor-pointer"
                      }`}
                    >
                      {barber.name}
                      {onLeave && (
                        <span className="ml-1.5 text-[10px] sm:text-xs font-bold">
                          (İzinli)
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* 3. RANDEVU SAATLERİ*/}
          <div className="bg-white border-2 border-[#1A1A1A] p-4 sm:p-8 md:p-10 w-full max-w-5xl shadow-[4px_4px_0px_0px_rgba(26,26,26,0.1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,0.1)]">
            <h3 className="text-lg sm:text-2xl font-black uppercase tracking-widest mb-5 sm:mb-8 text-[#1A1A1A]">
              RANDEVU SAATLERİ
            </h3>

            {!activeBarber ? (
              <p className="text-gray-500 font-bold text-base sm:text-lg border-2 border-dashed border-gray-300 p-6 sm:p-10 text-center">
                Bu tarihte müsait çalışan bulunmuyor. Lütfen başka bir gün
                seçin.
              </p>
            ) : loadingSlots ? (
              <p className="text-gray-500 font-bold text-base sm:text-xl animate-pulse">
                Saatler yükleniyor...
              </p>
            ) : visibleSlots.length === 0 ? (
              <p className="text-gray-500 font-bold text-base sm:text-lg border-2 border-dashed border-gray-300 p-6 sm:p-10 text-center">
                {activeBarber.name} için bu tarihte uygun saat bulunmuyor.
              </p>
            ) : (
              <>
                {visibleSlots.every((slot) => slot.booked) && (
                  <p className="text-gray-500 font-bold text-xs sm:text-sm mb-4 sm:mb-6 uppercase tracking-wider">
                    {activeBarber.name} için bu tarihteki tüm saatler dolu.
                  </p>
                )}
                <div className="grid grid-cols-3 sm:grid-cols-4 lg:grid-cols-4 xl:grid-cols-5 gap-2.5 sm:gap-4 xl:gap-5">
                  {visibleSlots.map((slot) =>
                    slot.booked ? (
                      <button
                        key={slot.id}
                        type="button"
                        disabled
                        title="Bu saat dolu"
                        className="px-2 sm:px-3 py-3 sm:py-4 border-2 border-gray-300 bg-gray-100 text-gray-400 text-center font-black text-base sm:text-xl cursor-not-allowed flex flex-col items-center justify-center leading-tight"
                      >
                        <span className="line-through">
                          {slot.startTime.slice(0, 5)}
                        </span>
                        <span className="text-[10px] font-bold uppercase tracking-wider mt-0.5">
                          Dolu
                        </span>
                      </button>
                    ) : (
                      <button
                        key={slot.id}
                        type="button"
                        onClick={() => setSelectedSlot(slot)}
                        className="px-2 sm:px-3 py-3 sm:py-4 border-2 border-[#1A1A1A] bg-white text-[#1A1A1A] text-center font-black text-base sm:text-xl hover:bg-[#DDD9C8] cursor-pointer transition-colors flex items-center justify-center"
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
            src={shop.coverImageUrl || "/barber.jpeg"}
            alt={shop.name}
            onError={(e) => {
              const img = e.currentTarget;
              if (!img.src.endsWith("/barber.jpeg")) {
                img.src = "/barber.jpeg";
              }
            }}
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
