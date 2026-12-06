import { useEffect, useState, type SyntheticEvent } from 'react';
import { useOutletContext } from 'react-router-dom';
import {
  banCustomer,
  extractApiErrorMessage,
  getBlacklist,
  unbanCustomer,
  type BlacklistEntry,
} from '../../services/api';
import type { AdminOutletContext } from './AdminLayout';
import { normalizeTurkishPhone } from '../../utils/phone';

export default function BlacklistPage() {
  const { adminProfile } = useOutletContext<AdminOutletContext>();
  const shopId = adminProfile.shopId;

  const [entries, setEntries] = useState<BlacklistEntry[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshCount, setRefreshCount] = useState(0);
  const [phone, setPhone] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [entryToUnban, setEntryToUnban] = useState<BlacklistEntry | null>(null);
  const [feedback, setFeedback] = useState<{
    type: 'success' | 'error';
    message: string;
  } | null>(null);

  useEffect(() => {
    let isMounted = true;

    const fetchBlacklist = async () => {
      try {
        const data = await getBlacklist(shopId);
        if (isMounted) setEntries(data);
      } catch (error) {
        if (isMounted) {
          setFeedback({
            type: 'error',
            message: extractApiErrorMessage(error, 'Kara liste yüklenirken bir hata oluştu.'),
          });
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    };

    fetchBlacklist();

    return () => {
      isMounted = false;
    };
  }, [shopId, refreshCount]);

  const handleBanSubmit = async (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    const normalizedPhone = normalizeTurkishPhone(phone);
    if (!normalizedPhone) {
      setFeedback({
        type: 'error',
        message: 'Geçerli bir Türkiye cep telefonu giriniz (Örn: 05XXXXXXXXX).',
      });
      return;
    }

    setSubmitting(true);
    setFeedback(null);
    try {
      await banCustomer(shopId, normalizedPhone, reason.trim() || 'Randevuya gelmedi');
      setPhone('');
      setReason('');
      setFeedback({ type: 'success', message: `${normalizedPhone} kara listeye eklendi.` });
      setRefreshCount((prev) => prev + 1);
    } catch (error) {
      setFeedback({
        type: 'error',
        message: extractApiErrorMessage(error, 'Müşteri kara listeye eklenemedi.'),
      });
    } finally {
      setSubmitting(false);
    }
  };

  const confirmUnban = async () => {
    if (!entryToUnban) return;
    const target = entryToUnban;
    setEntryToUnban(null);

    try {
      await unbanCustomer(shopId, target.id);
      setFeedback({
        type: 'success',
        message: `${target.customerPhone} kara listeden çıkarıldı.`,
      });
      setRefreshCount((prev) => prev + 1);
    } catch (error) {
      setFeedback({
        type: 'error',
        message: extractApiErrorMessage(error, 'Engel kaldırılırken bir hata oluştu.'),
      });
    }
  };

  return (
    <div className="max-w-5xl mx-auto">
      <h2 className="text-3xl sm:text-4xl md:text-5xl font-black tracking-tighter uppercase text-[#1A1A1A] mb-6 sm:mb-8">
        KARA LİSTE
      </h2>

      {feedback && (
        <div
          className={`p-4 mb-6 border-2 font-bold text-sm uppercase tracking-wide flex justify-between items-center ${
            feedback.type === 'success'
              ? 'bg-green-100 border-green-600 text-green-800'
              : 'bg-red-100 border-red-600 text-red-700'
          }`}
        >
          <span>{feedback.message}</span>
          <button onClick={() => setFeedback(null)} className="font-black ml-4 cursor-pointer">
            ✕
          </button>
        </div>
      )}

      {/* Manuel Kara Listeye Ekleme Formu */}
      <div className="bg-white border border-gray-200 p-4 sm:p-8 shadow-sm mb-6 sm:mb-8">
        <h3 className="text-xl font-black uppercase tracking-wider mb-4 text-[#1A1A1A]">
          NUMARA ENGELLE
        </h3>
        <form onSubmit={handleBanSubmit} className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <input
            type="tel"
            placeholder="05XXXXXXXXX"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            className="border border-gray-300 p-3 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium"
            required
          />
          <input
            type="text"
            placeholder="Sebep (Örn: Randevuya gelmedi)"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className="border border-gray-300 p-3 text-base outline-none focus:border-[#1A1A1A] bg-white font-medium"
          />
          <button
            type="submit"
            disabled={submitting}
            className="bg-[#1A1A1A] text-white py-3 px-6 font-bold uppercase tracking-wider hover:bg-black transition-colors disabled:opacity-50 cursor-pointer"
          >
            {submitting ? 'Ekleniyor...' : 'Kara Listeye Ekle'}
          </button>
        </form>
      </div>

      {/* Kara Liste Tablosu */}
      <div className="bg-white border border-gray-200 p-4 sm:p-8 shadow-sm">
        <h3 className="text-xl font-black uppercase tracking-wider mb-6 text-[#1A1A1A]">
          ENGELLİ NUMARALAR ({entries.length})
        </h3>

        {loading ? (
          <p className="text-gray-500 font-bold animate-pulse">Yükleniyor...</p>
        ) : entries.length === 0 ? (
          <p className="text-gray-500 font-bold py-6 text-center border-2 border-dashed border-gray-200">
            Kara listede henüz kimse bulunmuyor.
          </p>
        ) : (
          <div className="divide-y divide-gray-100">
            {entries.map((entry) => (
              <div
                key={entry.id}
                className="py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
              >
                <div>
                  <p className="font-black text-lg text-[#1A1A1A]">{entry.customerPhone}</p>
                  <p className="text-sm text-gray-600 font-medium">{entry.reason}</p>
                  {entry.bannedAt && (
                    <p className="text-xs text-gray-400 mt-1">
                      Tarih: {new Date(entry.bannedAt).toLocaleString('tr-TR')}
                    </p>
                  )}
                </div>
                <button
                  onClick={() => setEntryToUnban(entry)}
                  className="border-2 border-red-600 text-red-600 px-4 py-2 font-black text-xs uppercase tracking-wider hover:bg-red-600 hover:text-white transition-colors cursor-pointer self-start sm:self-auto"
                >
                  ENGELİ KALDIR
                </button>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Engel Kaldırma Onay Modalı */}
      {entryToUnban && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center z-50 p-4 backdrop-blur-sm">
          <div className="bg-[#F5F4EF] border-4 border-[#1A1A1A] p-5 sm:p-8 max-w-md w-full max-h-[90dvh] overflow-y-auto shadow-[4px_4px_0px_0px_rgba(26,26,26,1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,1)]">
            <h3 className="text-2xl font-black uppercase tracking-tighter text-[#1A1A1A] mb-2">
              ENGELİ KALDIR
            </h3>
            <p className="text-sm font-bold text-gray-700 mb-6">
              {entryToUnban.customerPhone} numaralı müşterinin engelini kaldırmak istediğinize emin
              misiniz?
            </p>
            <div className="flex gap-4">
              <button
                onClick={() => setEntryToUnban(null)}
                className="flex-1 border-2 border-[#1A1A1A] bg-white py-3 font-bold uppercase cursor-pointer"
              >
                Vazgeç
              </button>
              <button
                onClick={confirmUnban}
                className="flex-1 bg-red-600 border-2 border-red-600 text-white py-3 font-bold uppercase hover:bg-red-700 cursor-pointer"
              >
                Evet, Kaldır
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}