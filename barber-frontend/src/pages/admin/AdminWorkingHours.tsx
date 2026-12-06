import { useState, useEffect, type SyntheticEvent } from "react";
import { useOutletContext } from "react-router-dom";
import {
  createSingleSlot,
  extractApiErrorMessage,
  generateAllBarbersSlots,
  generateMultipleSlots,
  getAdminBarbers,
} from "../../services/api";
import type { Barber } from "../../types";
import type { AdminOutletContext } from "./AdminLayout";

const toHM = (t?: string | null) => (t ? t.slice(0, 5) : "10:00");

export default function AdminWorkingHours() {
  const { adminProfile } = useOutletContext<AdminOutletContext>();
  const shopId = adminProfile.shopId;

  const [activeBarbers, setActiveBarbers] = useState<Barber[]>([]);

  // Tek Slot State'leri
  const [singleBarberId, setSingleBarberId] = useState<string>("");
  const [singleDate, setSingleDate] = useState("");
  const [singleStart, setSingleStart] = useState("");
  const [singleEnd, setSingleEnd] = useState("");
  const [isSingleLoading, setIsSingleLoading] = useState(false);

  // Çoklu Slot State'leri
  const [multiTarget, setMultiTarget] = useState<string>("ALL"); // 'ALL' veya barberId
  const [multiDate, setMultiDate] = useState("");
  const [multiEndDate, setMultiEndDate] = useState("");
  const [multiStart, setMultiStart] = useState("10:00");
  const [multiEnd, setMultiEnd] = useState("20:00");
  const [multiDuration, setMultiDuration] = useState("45");
  const [isMultiLoading, setIsMultiLoading] = useState(false);

  const [modalConfig, setModalConfig] = useState<{
    isOpen: boolean;
    type: "success" | "error";
    title: string;
    message: string;
  }>({
    isOpen: false,
    type: "success",
    title: "",
    message: "",
  });

  useEffect(() => {
    let isMounted = true;

    const loadBarbers = async () => {
      try {
        const list = await getAdminBarbers(shopId);
        const actives = list.filter((b) => b.active);
        if (isMounted) {
          setActiveBarbers(actives);
          if (actives.length > 0) {
            setSingleBarberId(String(actives[0].id));
          }
        }
      } catch (error) {
        console.error("Çalışanlar çekilemedi:", error);
      }
    };

    loadBarbers();
    return () => {
      isMounted = false;
    };
  }, [shopId]);

  const handleMultiTargetChange = (value: string) => {
    setMultiTarget(value);
    if (value !== "ALL") {
      const selected = activeBarbers.find((b) => String(b.id) === value);
      if (selected) {
        setMultiStart(toHM(selected.defaultStartTime));
        setMultiEnd(toHM(selected.defaultEndTime));
        setMultiDuration(String(selected.defaultSlotDuration ?? 45));
      }
    }
  };

  const handleMultiStartDateChange = (newStartDate: string) => {
    setMultiDate(newStartDate);
    if (multiEndDate && multiEndDate < newStartDate) {
      setMultiEndDate(newStartDate);
    }
  };

  const closeModal = () =>
    setModalConfig((prev) => ({ ...prev, isOpen: false }));

  const handleSingleSubmit = async (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!singleBarberId) {
      setModalConfig({
        isOpen: true,
        type: "error",
        title: "ÇALIŞAN SEÇİN",
        message: "Lütfen bir çalışan seçin.",
      });
      return;
    }

    if (singleEnd <= singleStart) {
      setModalConfig({
        isOpen: true,
        type: "error",
        title: "GEÇERSİZ SAAT",
        message: "Bitiş saati başlangıç saatinden sonra olmalıdır.",
      });
      return;
    }

    setIsSingleLoading(true);
    try {
      await createSingleSlot(shopId, Number(singleBarberId), {
        slotDate: singleDate,
        startTime: `${singleStart}:00`,
        endTime: `${singleEnd}:00`,
      });
      setModalConfig({
        isOpen: true,
        type: "success",
        title: "İŞLEM BAŞARILI",
        message: "Tekli slot başarıyla oluşturuldu!",
      });
      setSingleStart("");
      setSingleEnd("");
    } catch (error) {
      setModalConfig({
        isOpen: true,
        type: "error",
        title: "İŞLEM BAŞARISIZ",
        message: extractApiErrorMessage(
          error,
          "Slot oluşturulurken bir hata oluştu.",
        ),
      });
    } finally {
      setIsSingleLoading(false);
    }
  };

  const handleMultiSubmit = async (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();

    if (multiTarget === "ALL") {
      if (!multiDate || !multiEndDate) {
        setModalConfig({
          isOpen: true,
          type: "error",
          title: "EKSİK TARİH",
          message: "Lütfen başlangıç ve bitiş tarihlerini seçin.",
        });
        return;
      }

      if (multiEndDate < multiDate) {
        setModalConfig({
          isOpen: true,
          type: "error",
          title: "GEÇERSİZ TARİH",
          message: "Bitiş tarihi başlangıç tarihinden önce olamaz.",
        });
        return;
      }

      setIsMultiLoading(true);
      try {
        const res = await generateAllBarbersSlots(
          shopId,
          multiDate,
          multiEndDate,
        );
        setModalConfig({
          isOpen: true,
          type: "success",
          title: "İŞLEM BAŞARILI",
          message:
            res?.message || "Tüm aktif çalışanlar için slotlar oluşturuldu!",
        });
      } catch (error) {
        setModalConfig({
          isOpen: true,
          type: "error",
          title: "İŞLEM BAŞARISIZ",
          message: extractApiErrorMessage(
            error,
            "Toplu slotlar oluşturulurken bir hata oluştu.",
          ),
        });
      } finally {
        setIsMultiLoading(false);
      }
      return;
    }

    if (multiEnd <= multiStart) {
      setModalConfig({
        isOpen: true,
        type: "error",
        title: "GEÇERSİZ SAAT",
        message: "Bitiş saati başlangıç saatinden sonra olmalıdır.",
      });
      return;
    }

    const durationNum = Number(multiDuration);
    if (!durationNum || durationNum <= 0) {
      setModalConfig({
        isOpen: true,
        type: "error",
        title: "GEÇERSİZ SÜRE",
        message: "Slot süresi 0'dan büyük bir sayı olmalıdır.",
      });
      return;
    }

    setIsMultiLoading(true);
    try {
      await generateMultipleSlots(shopId, Number(multiTarget), {
        date: multiDate,
        start: `${multiStart}:00`,
        end: `${multiEnd}:00`,
        duration: durationNum,
      });
      setModalConfig({
        isOpen: true,
        type: "success",
        title: "İŞLEM BAŞARILI",
        message: "Çoklu slotlar başarıyla oluşturuldu!",
      });
    } catch (error) {
      setModalConfig({
        isOpen: true,
        type: "error",
        title: "İŞLEM BAŞARISIZ",
        message: extractApiErrorMessage(
          error,
          "Çoklu slotlar oluşturulurken bir hata oluştu.",
        ),
      });
    } finally {
      setIsMultiLoading(false);
    }
  };

  return (
    <div className="max-w-7xl mx-auto relative">
      <h2 className="text-3xl sm:text-4xl md:text-5xl font-black tracking-tighter uppercase text-[#1A1A1A] mb-6 sm:mb-10">
        ÇALIŞMA SAATLERİ
      </h2>

      {activeBarbers.length === 0 && (
        <div className="bg-amber-100 border-2 border-amber-600 text-amber-900 p-4 mb-8 font-bold text-sm">
          Aktif çalışan bulunmuyor. Slot oluşturabilmek için önce Çalışanlar
          sayfasından aktif bir çalışan ekleyin.
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 sm:gap-8">
        {/* TEK SLOT OLUŞTUR KARTI */}
        <div className="bg-white border border-gray-200 p-4 sm:p-8 shadow-sm">
          <h3 className="text-xl font-black uppercase tracking-wider mb-6 text-[#1A1A1A]">
            TEK SLOT OLUŞTUR
          </h3>
          <form onSubmit={handleSingleSubmit} className="space-y-5">
            <div>
              <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                Çalışan
              </label>
              <select
                value={singleBarberId}
                onChange={(e) => setSingleBarberId(e.target.value)}
                className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                required
              >
                {activeBarbers.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.name} ({toHM(b.defaultStartTime)} –{" "}
                    {toHM(b.defaultEndTime)})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                Gün
              </label>
              <input
                type="date"
                value={singleDate}
                onChange={(e) => setSingleDate(e.target.value)}
                className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                required
              />
            </div>
            <div>
              <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                Başlangıç Saati
              </label>
              <input
                type="time"
                value={singleStart}
                onChange={(e) => setSingleStart(e.target.value)}
                className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                required
              />
            </div>
            <div>
              <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                Bitiş Saati
              </label>
              <input
                type="time"
                value={singleEnd}
                onChange={(e) => setSingleEnd(e.target.value)}
                className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                required
              />
            </div>
            <div className="pt-2">
              <button
                type="submit"
                disabled={isSingleLoading || activeBarbers.length === 0}
                className="w-full sm:w-auto bg-[#1A1A1A] text-white px-8 py-4 font-bold hover:bg-black transition-colors disabled:opacity-50 uppercase tracking-wider cursor-pointer"
              >
                {isSingleLoading ? "Oluşturuluyor..." : "Slot Oluştur"}
              </button>
            </div>
          </form>
        </div>

        {/* ÇOKLU SLOT OLUŞTUR KARTI */}
        <div className="bg-white border border-gray-200 p-4 sm:p-8 shadow-sm">
          <h3 className="text-xl font-black uppercase tracking-wider mb-6 text-[#1A1A1A]">
            ÇOKLU SLOT OLUŞTUR
          </h3>
          <form onSubmit={handleMultiSubmit} className="space-y-5">
            <div>
              <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                Çalışan
              </label>
              <select
                value={multiTarget}
                onChange={(e) => handleMultiTargetChange(e.target.value)}
                className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
              >
                <option value="ALL">
                  Tüm Aktif Çalışanlar (Kendi Varsayılan Saatlerine Göre)
                </option>
                {activeBarbers.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.name} ({toHM(b.defaultStartTime)} –{" "}
                    {toHM(b.defaultEndTime)}, {b.defaultSlotDuration} dk)
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                {multiTarget === "ALL" ? "Başlangıç Günü" : "Gün"}
              </label>
              <input
                type="date"
                value={multiDate}
                onChange={(e) => handleMultiStartDateChange(e.target.value)}
                className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                required
              />
            </div>

            {multiTarget === "ALL" ? (
              <>
                <div>
                  <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                    Bitiş Günü
                  </label>
                  <input
                    type="date"
                    value={multiEndDate}
                    min={multiDate}
                    onChange={(e) => setMultiEndDate(e.target.value)}
                    className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                    required
                  />
                </div>
                <p className="text-xs font-medium text-gray-500 bg-[#F5F4EF] p-4 border border-gray-200">
                  Her aktif çalışan için kendi mesai saatleri ve slot süresi
                  kullanılır. İzin günleri ve izin tarih aralıkları otomatik
                  atlanır; mevcut slotlar bozulmaz.
                </p>
              </>
            ) : (
              <>
                <div>
                  <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                    Başlangıç Saati
                  </label>
                  <input
                    type="time"
                    value={multiStart}
                    onChange={(e) => setMultiStart(e.target.value)}
                    className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                    required
                  />
                </div>
                <div>
                  <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                    Bitiş Saati
                  </label>
                  <input
                    type="time"
                    value={multiEnd}
                    onChange={(e) => setMultiEnd(e.target.value)}
                    className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                    required
                  />
                </div>
                <div>
                  <label className="block text-sm font-bold mb-2 text-[#1A1A1A]">
                    Slot Süresi (dk)
                  </label>
                  <input
                    type="number"
                    min={5}
                    value={multiDuration}
                    onChange={(e) => setMultiDuration(e.target.value)}
                    placeholder="45"
                    className="w-full min-w-0 border border-gray-300 p-3 sm:p-4 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium text-gray-800"
                    required
                  />
                </div>
              </>
            )}

            <div className="pt-2">
              <button
                type="submit"
                disabled={isMultiLoading || activeBarbers.length === 0}
                className="w-full sm:w-auto bg-[#1A1A1A] text-white px-8 py-4 font-bold hover:bg-black transition-colors disabled:opacity-50 uppercase tracking-wider cursor-pointer"
              >
                {isMultiLoading ? "Oluşturuluyor..." : "Slotları Oluştur"}
              </button>
            </div>
          </form>
        </div>
      </div>

      {/* BİLDİRİM MODALI */}
      {modalConfig.isOpen && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center z-50 p-4 backdrop-blur-sm">
          <div className="bg-[#F5F4EF] border-4 border-[#1A1A1A] p-5 sm:p-8 max-w-md w-full max-h-[90dvh] overflow-y-auto shadow-[4px_4px_0px_0px_rgba(26,26,26,1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,1)] relative">
            <div
              className={`inline-block px-3 py-1 text-xs font-black uppercase tracking-widest text-white mb-4 ${
                modalConfig.type === "success" ? "bg-[#1A1A1A]" : "bg-red-600"
              }`}
            >
              {modalConfig.type === "success" ? "BAŞARILI" : "HATA"}
            </div>
            <h3 className="text-2xl font-black uppercase tracking-tighter text-[#1A1A1A] mb-2">
              {modalConfig.title}
            </h3>
            <p className="text-gray-700 font-bold text-sm mb-6">
              {modalConfig.message}
            </p>
            <button
              onClick={closeModal}
              className="w-full bg-[#1A1A1A] text-white py-3 font-black uppercase tracking-widest border-2 border-[#1A1A1A] hover:bg-black transition-colors cursor-pointer"
            >
              TAMAM
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
