import { useEffect, useRef, useState, type SyntheticEvent } from "react";
import { cancelAppointment, extractApiErrorMessage } from "../../services/api";

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onSuccess?: () => void;
}

type Step = "form" | "confirm";

export default function CancelAppointmentModal({
  isOpen,
  onClose,
  onSuccess,
}: Props) {
  const [step, setStep] = useState<Step>("form");
  const [cancelCode, setCancelCode] = useState("");
  const [isCanceling, setIsCanceling] = useState(false);
  const [message, setMessage] = useState<{
    type: "success" | "error";
    text: string;
  } | null>(null);
  const closeTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (closeTimerRef.current !== null) {
        window.clearTimeout(closeTimerRef.current);
      }
    };
  }, []);

  if (!isOpen) return null;

  const handleInitialSubmit = (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!cancelCode.trim()) {
      setMessage({ type: "error", text: "Lütfen iptal kodunuzu girin." });
      return;
    }
    setStep("confirm");
    setMessage(null);
  };

  // 2. Adım: Kullanıcı "Evet" derse API'ye istek at
  const handleConfirmCancel = async () => {
    setIsCanceling(true);
    setMessage(null);

    try {
      await cancelAppointment(cancelCode.trim());
      onSuccess?.();

      setMessage({
        type: "success",
        text: "Randevunuz başarıyla iptal edildi.",
      });
      setCancelCode("");
      setStep("form");

      if (closeTimerRef.current !== null) {
        window.clearTimeout(closeTimerRef.current);
      }
      closeTimerRef.current = window.setTimeout(() => {
        closeTimerRef.current = null;
        handleClose();
      }, 2500);
    } catch (error) {
      console.error("İptal hatası:", error);
      setMessage({
        type: "error",
        text: extractApiErrorMessage(
          error,
          "İptal işlemi başarısız. Girdiğiniz kodu kontrol edin.",
        ),
      });
      setStep("form");
    } finally {
      setIsCanceling(false);
    }
  };
  const handleClose = () => {
    if (closeTimerRef.current !== null) {
      window.clearTimeout(closeTimerRef.current);
      closeTimerRef.current = null;
    }
    setStep("form");
    setCancelCode("");
    setMessage(null);
    onClose();
  };

  return (
    <div className="fixed inset-0 bg-black/80 flex items-center justify-center z-50 p-3 sm:p-4 backdrop-blur-sm">
      <div className="bg-[#F6F5EFFF] p-5 sm:p-8 w-full max-w-md max-h-[90dvh] overflow-y-auto shadow-2xl relative border-4 border-[#1A1A1A]">
        {/* Çarpı (Kapat) Butonu */}
        <button
          type="button"
          onClick={handleClose}
          aria-label="Kapat"
          className="absolute top-2 right-2 w-11 h-11 flex items-center justify-center font-black text-xl text-[#1A1A1A] hover:text-red-600 transition-colors cursor-pointer"
        >
          ✕
        </button>

        {step === "form" ? (
          /* 1. ADIM: İPTAL FORMU */
          <>
            <h3 className="text-2xl font-black uppercase tracking-tighter mb-2 pr-10 text-[#1A1A1A]">
              RANDEVU İPTAL ET
            </h3>
            <p className="text-gray-600 text-sm mb-6 font-medium">
              Lütfen randevu oluştururken verilen iptal kodunu giriniz.
            </p>

            {/* Başarı veya Hata Mesajı Alanı */}
            {message && (
              <div
                className={`p-4 mb-6 font-bold text-sm border-2 uppercase tracking-wide ${
                  message.type === "success"
                    ? "bg-green-100 border-green-600 text-green-700"
                    : "bg-red-100 border-red-600 text-red-700"
                }`}
              >
                {message.text}
              </div>
            )}

            <form onSubmit={handleInitialSubmit} className="space-y-5">
              <div>
                <label className="block text-sm font-bold mb-1 text-[#1A1A1A] uppercase tracking-wider">
                  İptal Kodu
                </label>
                <input
                  type="text"
                  placeholder="Kodunuz"
                  value={cancelCode}
                  onChange={(e) => {
                    setCancelCode(e.target.value);
                    setMessage(null); // Kullanıcı yazmaya başladığında hatayı gizle
                  }}
                  className="w-full border-2 border-[#1A1A1A] p-3 outline-none focus:bg-gray-100 transition-colors bg-white font-bold text-base text-gray-800 tracking-widest uppercase"
                />
              </div>

              <div className="pt-2">
                <button
                  type="submit"
                  className="w-full bg-[#1A1A1A] border-2 border-[#1A1A1A] text-white py-4 font-bold hover:bg-black transition-colors cursor-pointer uppercase tracking-widest text-sm"
                >
                  Randevuyu İptal Et
                </button>
              </div>
            </form>
          </>
        ) : (
          /* 2. ADIM: ONAY EKRANI (Brutalist Tasarım) */
          <div className="text-center py-4 pt-8 sm:pt-4">
            <div className="bg-red-100 border-4 border-red-600 p-4 sm:p-6 mb-5 sm:mb-6">
              <h3 className="text-2xl sm:text-3xl font-black uppercase tracking-tighter text-red-600 mb-2">
                EMİN MİSİNİZ?
              </h3>
              <p className="text-red-800 font-bold text-sm uppercase tracking-wide">
                Bu randevu kalıcı olarak silinecek ve işlem geri
                alınamayacaktır.
              </p>
            </div>

            <div className="flex flex-col-reverse sm:flex-row gap-3 sm:gap-4">
              <button
                onClick={() => setStep("form")}
                disabled={isCanceling}
                className="w-full sm:flex-1 border-2 border-[#1A1A1A] bg-white text-[#1A1A1A] py-3 sm:py-4 text-sm sm:text-base font-black uppercase tracking-wider sm:tracking-widest hover:bg-gray-100 transition-colors cursor-pointer disabled:opacity-50"
              >
                Vazgeç
              </button>
              <button
                onClick={handleConfirmCancel}
                disabled={isCanceling}
                className="w-full sm:flex-1 border-2 border-red-600 bg-red-600 text-white py-3 sm:py-4 text-sm sm:text-base font-black uppercase tracking-wider sm:tracking-widest hover:bg-red-700 hover:border-red-700 transition-colors cursor-pointer disabled:opacity-50"
              >
                {isCanceling ? "SİLİNİYOR..." : "EVET, SİL"}
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
