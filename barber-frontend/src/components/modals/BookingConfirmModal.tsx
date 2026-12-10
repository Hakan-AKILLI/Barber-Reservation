import { useState } from "react";
import { bookAppointment, extractApiErrorMessage } from "../../services/api";
import type { TimeSlot } from "../../types";
import { normalizeTurkishPhone } from "../../utils/phone";

interface Props {
  isOpen: boolean;
  onClose: () => void;
  selectedSlot: TimeSlot | null;
  onSuccess: () => void;
}

export default function BookingConfirmModal({
  isOpen,
  onClose,
  selectedSlot,
  onSuccess,
}: Props) {
  const [customerName, setCustomerName] = useState("");
  const [customerPhone, setCustomerPhone] = useState("");
  const [serviceType, setServiceType] = useState("");
  const [pnrCode, setPnrCode] = useState<string | null>(null);
  const [isBooking, setIsBooking] = useState(false);
  const [isCopied, setIsCopied] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  if (!isOpen || !selectedSlot) return null;

  const handleBook = async () => {
    setErrorMessage(null);

    const trimmedName = customerName.trim();
    const trimmedPhone = customerPhone.trim();
    const trimmedService = serviceType.trim();

    // 1. KONTROL: Boş alan var mı?
    if (!trimmedName || !trimmedPhone || !trimmedService) {
      setErrorMessage("Lütfen ad, telefon ve talep alanlarını doldurun.");
      return;
    }

    // 2. KONTROL: Telefon numarası kontrolü ve normalizasyon
    const normalizedPhone = normalizeTurkishPhone(trimmedPhone);
    if (!normalizedPhone) {
      setErrorMessage(
        "Geçerli bir Türkiye cep telefonu giriniz (Örn: 05XX XXX XX XX).",
      );
      return;
    }

    setIsBooking(true);
    try {
      const result = await bookAppointment({
        timeSlotId: selectedSlot.id,
        customerName: trimmedName,
        customerPhone: normalizedPhone,
        serviceType: trimmedService,
      });
      setPnrCode(result.cancellationCode || result.pnrCode || "KOD-ALINAMADI");
    } catch (error) {
      console.error("Randevu oluşturulurken hata:", error);
      setErrorMessage(
        extractApiErrorMessage(
          error,
          "Randevu oluşturulamadı. Lütfen tekrar deneyin.",
        ),
      );
    } finally {
      setIsBooking(false);
    }
  };

  const handleCopy = async () => {
    if (!pnrCode || !navigator.clipboard?.writeText) return;
    try {
      await navigator.clipboard.writeText(pnrCode);
      setIsCopied(true);
      setTimeout(() => setIsCopied(false), 2000);
    } catch {
      // Pano erişimi reddedilirse sessizce geç
    }
  };

  const handleResetAndClose = () => {
    setCustomerName("");
    setCustomerPhone("");
    setServiceType("");
    setPnrCode(null);
    setErrorMessage(null);
    onClose();
  };

  return (
    <div className="fixed inset-0 bg-black/80 flex items-center justify-center z-50 p-3 sm:p-4">
      <div className="bg-[#F6F5EFFF] flex flex-col md:flex-row gap-5 sm:gap-8 p-5 sm:p-8 w-full max-w-4xl max-h-[90dvh] overflow-y-auto shadow-2xl relative border-4 border-[#1A1A1A]">
        <div className="flex-1 min-w-0">
          <h3 className="text-2xl sm:text-3xl font-black uppercase tracking-tighter mb-4 sm:mb-6 text-[#1A1A1A]">
            RANDEVU ONAYI
          </h3>
          <div className="bg-[#1A1A1A] text-white p-3 sm:p-4 mb-5 sm:mb-6 font-bold text-sm sm:text-lg tracking-wider break-words">
            [{selectedSlot.slotDate}] • [{selectedSlot.startTime.slice(0, 5)}]
            {selectedSlot.barber?.name
              ? ` • [${selectedSlot.barber.name.toUpperCase()}]`
              : ""}
          </div>

          {!pnrCode && (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                void handleBook();
              }}
              className="space-y-4"
            >
              {/* TASARIMA UYGUN HATA MESAJI KUTUSU */}
              {errorMessage && (
                <div className="bg-red-100 border-2 border-red-600 text-red-600 p-3 font-bold text-sm uppercase tracking-wide">
                  {errorMessage}
                </div>
              )}

              <div>
                <label className="block text-sm font-bold mb-1 text-[#1A1A1A]">
                  Ad Soyad
                </label>
                <input
                  type="text"
                  placeholder="Adınız"
                  value={customerName}
                  onChange={(e) => {
                    setCustomerName(e.target.value);
                    setErrorMessage(null);
                  }}
                  className="w-full border border-gray-300 p-3 outline-none focus:border-[#1A1A1A] bg-white font-medium text-base text-gray-900"
                />
              </div>
              <div>
                <label className="block text-sm font-bold mb-1 text-[#1A1A1A]">
                  Telefon
                </label>
                <input
                  type="tel"
                  placeholder="05XX XXX XX XX"
                  value={customerPhone}
                  onChange={(e) => {
                    setCustomerPhone(e.target.value);
                    setErrorMessage(null);
                  }}
                  className="w-full border border-gray-300 p-3 outline-none focus:border-[#1A1A1A] bg-white font-medium text-base text-gray-900"
                />
              </div>
              <div>
                <label className="block text-sm font-bold mb-1 text-[#1A1A1A]">
                  Talep
                </label>
                <input
                  type="text"
                  placeholder="Örn. Saç + Sakal"
                  value={serviceType}
                  onChange={(e) => {
                    setServiceType(e.target.value);
                    setErrorMessage(null);
                  }}
                  className="w-full border border-gray-300 p-3 outline-none focus:border-[#1A1A1A] bg-white font-medium text-base text-gray-900"
                />
              </div>
              <div className="flex flex-col-reverse sm:flex-row gap-3 sm:gap-4 pt-3 sm:pt-4">
                <button
                  type="button"
                  onClick={handleResetAndClose}
                  className="w-full sm:flex-1 border-2 border-[#1A1A1A] py-3 text-sm sm:text-base font-bold text-[#1A1A1A] hover:bg-gray-200 cursor-pointer uppercase"
                >
                  İptal
                </button>
                <button
                  type="submit"
                  disabled={isBooking}
                  className="w-full sm:flex-1 bg-[#1A1A1A] border-2 border-[#1A1A1A] text-white py-3 text-sm sm:text-base font-bold hover:bg-black disabled:opacity-50 cursor-pointer uppercase"
                >
                  {isBooking ? "Onaylanıyor..." : "Randevuyu Onayla"}
                </button>
              </div>
            </form>
          )}
        </div>

        {pnrCode && (
          <div className="flex-1 border-2 border-[#1A1A1A] p-5 sm:p-8 flex flex-col justify-center bg-white">
            <h4 className="text-xl font-black uppercase tracking-wide mb-2 text-[#1A1A1A]">
              RANDEVUNUZ OLUŞTURULDU
            </h4>
            <p className="text-gray-600 font-medium mb-6">
              İptal etmek isterseniz kodunuz:
            </p>
            <div className="border-2 border-dashed border-[#1A1A1A] py-5 sm:py-6 flex flex-col items-center justify-center">
              <span className="text-2xl sm:text-4xl font-black tracking-wider sm:tracking-widest mb-4 text-[#1A1A1A] break-all text-center px-2">
                {pnrCode}
              </span>
              <button
                onClick={handleCopy}
                className={`text-sm font-bold border-2 px-4 py-2 cursor-pointer transition-colors ${isCopied ? "border-green-600 bg-green-600 text-white" : "border-[#1A1A1A] text-[#1A1A1A] hover:bg-[#1A1A1A] hover:text-white"}`}
              >
                {isCopied ? "KOPYALANDI ✓" : "KOPYALA"}
              </button>
            </div>
            <button
              onClick={() => {
                handleResetAndClose();
                onSuccess();
              }}
              className="mt-6 sm:mt-8 bg-[#1A1A1A] text-white py-3 px-6 font-bold hover:bg-black w-full cursor-pointer uppercase"
            >
              ANA SAYFAYA DÖN
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
