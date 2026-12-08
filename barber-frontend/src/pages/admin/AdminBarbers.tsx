import { useEffect, useMemo, useState, type SyntheticEvent } from 'react';
import { useOutletContext } from 'react-router-dom';
import {
  createBarber,
  deleteBarber,
  extractApiErrorMessage,
  getAdminBarbers,
  updateBarber,
  updateBarberSchedule,
  updateBarberStatus,
} from '../../services/api';
import type { Barber, DayOfWeek } from '../../types';
import type { AdminOutletContext } from './AdminLayout';
import { normalizeTurkishPhone } from '../../utils/phone';

const DAY_LABELS: Record<DayOfWeek, string> = {
  MONDAY: 'Pazartesi',
  TUESDAY: 'Salı',
  WEDNESDAY: 'Çarşamba',
  THURSDAY: 'Perşembe',
  FRIDAY: 'Cuma',
  SATURDAY: 'Cumartesi',
  SUNDAY: 'Pazar',
};

const DAY_OPTIONS: DayOfWeek[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

const toHM = (t?: string | null) => (t ? t.slice(0, 5) : '10:00');

const formatShortDate = (iso?: string | null) => {
  if (!iso) return '';
  const [, m, d] = iso.split('-');
  return `${d}.${m}`;
};

export default function AdminBarbers() {
  const { adminProfile } = useOutletContext<AdminOutletContext>();
  const shopId = adminProfile.shopId;

  const [barbers, setBarbers] = useState<Barber[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshCount, setRefreshCount] = useState(0);

  // Bildirim banner'ı
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  // Ekle / Düzenle Modalı
  const [isFormModalOpen, setIsFormModalOpen] = useState(false);
  const [editingBarber, setEditingBarber] = useState<Barber | null>(null);
  const [formName, setFormName] = useState('');
  const [formPhone, setFormPhone] = useState('');
  const [formSpecialty, setFormSpecialty] = useState('');
  const [formStart, setFormStart] = useState('10:00');
  const [formEnd, setFormEnd] = useState('20:00');
  const [formDuration, setFormDuration] = useState('45');
  const [formDayOff, setFormDayOff] = useState<string>('SUNDAY');
  const [formError, setFormError] = useState<string | null>(null);
  const [isSavingForm, setIsSavingForm] = useState(false);

  // Saatler / İzin Modalı
  const [scheduleBarber, setScheduleBarber] = useState<Barber | null>(null);
  const [schedStart, setSchedStart] = useState('10:00');
  const [schedEnd, setSchedEnd] = useState('20:00');
  const [schedDuration, setSchedDuration] = useState('45');
  const [schedDayOff, setSchedDayOff] = useState<string>('');
  const [leaveStart, setLeaveStart] = useState('');
  const [leaveEnd, setLeaveEnd] = useState('');
  const [conflictWarning, setConflictWarning] = useState<string | null>(null);
  const [isSavingSchedule, setIsSavingSchedule] = useState(false);

  // Silme Onay Modalı
  const [barberToDelete, setBarberToDelete] = useState<Barber | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  useEffect(() => {
    let isMounted = true;

    const loadBarbers = async () => {
      try {
        const data = await getAdminBarbers(shopId);
        if (isMounted) setBarbers(data);
      } catch (error) {
        if (isMounted) {
          setFeedback({
            type: 'error',
            message: extractApiErrorMessage(error, 'Çalışanlar yüklenirken bir hata oluştu.'),
          });
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    };

    loadBarbers();
    return () => {
      isMounted = false;
    };
  }, [shopId, refreshCount]);

  const stats = useMemo(() => {
    const activeWorking = barbers.filter((b) => b.active && !b.onLeaveToday).length;
    const onLeaveToday = barbers.filter((b) => b.active && b.onLeaveToday).length;
    const passive = barbers.filter((b) => !b.active).length;
    return { activeWorking, onLeaveToday, passive };
  }, [barbers]);

  const openCreateModal = () => {
    setEditingBarber(null);
    setFormName('');
    setFormPhone('');
    setFormSpecialty('');
    setFormStart('10:00');
    setFormEnd('20:00');
    setFormDuration('45');
    setFormDayOff('SUNDAY');
    setFormError(null);
    setIsFormModalOpen(true);
  };

  const openEditModal = (barber: Barber) => {
    setEditingBarber(barber);
    setFormName(barber.name);
    setFormPhone(barber.phone ?? '');
    setFormSpecialty(barber.specialty ?? '');
    setFormStart(toHM(barber.defaultStartTime));
    setFormEnd(toHM(barber.defaultEndTime));
    setFormDuration(String(barber.defaultSlotDuration ?? 45));
    setFormDayOff(barber.dayOff ?? '');
    setFormError(null);
    setIsFormModalOpen(true);
  };

  const openScheduleModal = (barber: Barber) => {
    setScheduleBarber(barber);
    setSchedStart(toHM(barber.defaultStartTime));
    setSchedEnd(toHM(barber.defaultEndTime));
    setSchedDuration(String(barber.defaultSlotDuration ?? 45));
    setSchedDayOff(barber.dayOff ?? '');
    setLeaveStart(barber.leaveStartDate ?? '');
    setLeaveEnd(barber.leaveEndDate ?? '');
    setConflictWarning(null);
  };

  const handleFormSubmit = async (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!formName.trim()) return;

    const trimmedPhone = formPhone.trim();
    let normalizedPhone: string | undefined;
    if (trimmedPhone) {
      const parsed = normalizeTurkishPhone(trimmedPhone);
      if (!parsed) {
        setFormError('Geçerli bir Türkiye cep telefonu giriniz (Örn: 05XX XXX XX XX).');
        return;
      }
      normalizedPhone = parsed;
    }

    setFormError(null);
    setIsSavingForm(true);
    setFeedback(null);
    try {
      const basePayload = {
        name: formName.trim(),
        phone: normalizedPhone,
        specialty: formSpecialty.trim() || undefined,
      };

      if (editingBarber) {
        await updateBarber(shopId, editingBarber.id, basePayload);
        setFeedback({ type: 'success', message: `${basePayload.name} bilgileri güncellendi.` });
      } else {
        await createBarber(shopId, {
          ...basePayload,
          defaultStartTime: `${formStart}:00`,
          defaultEndTime: `${formEnd}:00`,
          defaultSlotDuration: Number(formDuration) || 45,
          dayOff: (formDayOff || null) as DayOfWeek | null,
        });
        setFeedback({ type: 'success', message: `${basePayload.name} çalışanlara eklendi.` });
      }

      setIsFormModalOpen(false);
      setRefreshCount((prev) => prev + 1);
    } catch (error) {
      setFeedback({
        type: 'error',
        message: extractApiErrorMessage(error, 'Çalışan kaydedilirken bir hata oluştu.'),
      });
    } finally {
      setIsSavingForm(false);
    }
  };

  const handleToggleActive = async (barber: Barber) => {
    setFeedback(null);
    try {
      await updateBarberStatus(shopId, barber.id, !barber.active);
      setRefreshCount((prev) => prev + 1);
    } catch (error) {
      setFeedback({
        type: 'error',
        message: extractApiErrorMessage(error, 'Çalışan durumu güncellenemedi.'),
      });
    }
  };

  const submitSchedule = async (cancelConflictingAppointments: boolean) => {
    if (!scheduleBarber) return;
    setIsSavingSchedule(true);
    setConflictWarning(null);

    try {
      await updateBarberSchedule(shopId, scheduleBarber.id, {
        defaultStartTime: `${schedStart}:00`,
        defaultEndTime: `${schedEnd}:00`,
        defaultSlotDuration: Number(schedDuration) || 45,
        dayOff: (schedDayOff || null) as DayOfWeek | null,
        leaveStartDate: leaveStart || null,
        leaveEndDate: leaveEnd || null,
        cancelConflictingAppointments,
      });

      setScheduleBarber(null);
      setFeedback({
        type: 'success',
        message: `${scheduleBarber.name} için saat ve izin bilgileri güncellendi.`,
      });
      setRefreshCount((prev) => prev + 1);
    } catch (error: unknown) {
      const status =
        typeof error === 'object' && error !== null && 'response' in error
          ? (error as { response?: { status?: number } }).response?.status
          : undefined;
      const msg = extractApiErrorMessage(error, 'Saat / izin bilgileri kaydedilemedi.');

      if (status === 409) {
        setConflictWarning(msg);
      } else {
        setFeedback({ type: 'error', message: msg });
        setScheduleBarber(null);
      }
    } finally {
      setIsSavingSchedule(false);
    }
  };

  const handleScheduleFormSubmit = async (e: SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    await submitSchedule(false);
  };

  const confirmDeleteBarber = async () => {
    if (!barberToDelete) return;
    setIsDeleting(true);
    try {
      const result = await deleteBarber(shopId, barberToDelete.id);
      setBarberToDelete(null);
      setFeedback({
        type: 'success',
        message: result?.message || 'Çalışan silindi.',
      });
      setRefreshCount((prev) => prev + 1);
    } catch (error) {
      setFeedback({
        type: 'error',
        message: extractApiErrorMessage(error, 'Çalışan silinirken bir hata oluştu.'),
      });
      setBarberToDelete(null);
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <div className="max-w-7xl mx-auto">
      {/* BAŞLIK */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6 sm:mb-8">
        <h2 className="text-3xl sm:text-4xl md:text-5xl font-black tracking-tighter uppercase text-[#1A1A1A]">
          ÇALIŞANLAR
        </h2>

        <button
          onClick={openCreateModal}
          className="bg-[#1A1A1A] text-white px-6 py-3 font-bold uppercase tracking-wider hover:bg-black transition-colors self-start sm:self-auto cursor-pointer"
        >
          + ÇALIŞAN EKLE
        </button>
      </div>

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

      {/* 3 İSTATİSTİK KUTUSU */}
      <div className="grid grid-cols-3 gap-2.5 sm:gap-6 mb-6 sm:mb-10">
        <div className="bg-white border border-gray-200 p-3 sm:p-8 shadow-sm">
          <p className="text-gray-500 font-bold text-xs sm:text-sm mb-2">Aktif Çalışan</p>
          <span className="text-xl sm:text-5xl font-black tracking-normal sm:tracking-widest text-[#1A1A1A]">
            [ {stats.activeWorking} ]
          </span>
        </div>
        <div className="bg-white border border-gray-200 p-3 sm:p-8 shadow-sm">
          <p className="text-gray-500 font-bold text-xs sm:text-sm mb-2">Bugün İzinli</p>
          <span className="text-xl sm:text-5xl font-black tracking-normal sm:tracking-widest text-amber-600">
            [ {stats.onLeaveToday} ]
          </span>
        </div>
        <div className="bg-white border border-gray-200 p-3 sm:p-8 shadow-sm">
          <p className="text-gray-500 font-bold text-xs sm:text-sm mb-2">Pasif Çalışan</p>
          <span className="text-xl sm:text-5xl font-black tracking-normal sm:tracking-widest text-gray-400">
            [ {stats.passive} ]
          </span>
        </div>
      </div>

      {/* ÇALIŞAN LİSTESİ */}
      <div className="bg-white border border-gray-200 p-4 sm:p-8 shadow-sm">
        <h3 className="text-lg font-black uppercase tracking-wider text-[#1A1A1A] pb-4 border-b border-gray-200 mb-6">
          ÇALIŞAN LİSTESİ • {barbers.length} KİŞİ
        </h3>

        {loading ? (
          <p className="text-gray-500 font-bold animate-pulse py-6">Çalışanlar yükleniyor...</p>
        ) : barbers.length === 0 ? (
          <p className="text-gray-500 font-bold py-8 text-center border-2 border-dashed border-gray-200">
            Henüz çalışan eklenmemiş. Sağ üstteki "+ ÇALIŞAN EKLE" butonundan ekleyebilirsiniz.
          </p>
        ) : (
          <div className="space-y-4">
            {barbers.map((barber) => {
              const isOnLeave = barber.active && barber.onLeaveToday;
              const isPassive = !barber.active;
              const hasDateLeave = Boolean(barber.leaveStartDate && barber.leaveEndDate);

              return (
                <div
                  key={barber.id}
                  className={`bg-[#F5F4EF] p-4 sm:p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4 ${
                    isOnLeave ? 'border-l-4 border-amber-500' : ''
                  }`}
                >
                  <div>
                    <div className="flex items-center flex-wrap gap-2 mb-1">
                      <span
                        className={`font-black text-base ${
                          isPassive ? 'text-gray-400' : 'text-[#1A1A1A]'
                        }`}
                      >
                        {barber.name}
                        {barber.phone
                          ? ` • ${normalizeTurkishPhone(barber.phone) ?? barber.phone}`
                          : ''}
                      </span>

                      {isPassive ? (
                        <span className="text-xs font-black uppercase tracking-widest text-gray-400 ml-2">
                          PASİF
                        </span>
                      ) : isOnLeave ? (
                        <span className="text-xs font-black uppercase tracking-widest text-amber-600 ml-2">
                          {hasDateLeave
                            ? `İZİNDE (${formatShortDate(barber.leaveStartDate)} – ${formatShortDate(barber.leaveEndDate)})`
                            : 'BUGÜN İZİNLİ'}
                        </span>
                      ) : (
                        <span className="text-xs font-black uppercase tracking-widest text-blue-600 ml-2">
                          AKTİF
                        </span>
                      )}
                    </div>

                    <p className={`text-xs font-medium ${isPassive ? 'text-gray-400' : 'text-gray-500'}`}>
                      {isPassive ? (
                        <>
                          {barber.specialty ? `${barber.specialty} • ` : ''}
                          Müşteri tarafında görünmüyor
                        </>
                      ) : (
                        <>
                          {barber.specialty ? `${barber.specialty} • ` : ''}
                          {toHM(barber.defaultStartTime)} – {toHM(barber.defaultEndTime)}
                          {barber.dayOff ? ` • İzin günü: ${DAY_LABELS[barber.dayOff]}` : ''}
                        </>
                      )}
                    </p>
                  </div>

                  {/* SAĞ KONTROLLER */}
                  <div className="flex items-center flex-wrap gap-3">
                    {/* Aktif/Pasif Toggle Switch */}
                    <button
                      type="button"
                      role="switch"
                      aria-checked={barber.active}
                      onClick={() => handleToggleActive(barber)}
                      title={barber.active ? 'Pasife Al' : 'Aktif Et'}
                      className={`w-12 h-7 rounded-full p-1 transition-colors cursor-pointer flex items-center ${
                        barber.active ? 'bg-[#1A1A1A] justify-end' : 'bg-gray-300 justify-start'
                      }`}
                    >
                      <span className="w-5 h-5 rounded-full bg-white shadow block" />
                    </button>

                    <button
                      onClick={() => openScheduleModal(barber)}
                      className="border-2 border-[#1A1A1A] bg-white text-[#1A1A1A] px-4 py-2 text-xs font-black uppercase tracking-wider hover:bg-[#1A1A1A] hover:text-white transition-colors cursor-pointer"
                    >
                      SAATLER / İZİN
                    </button>

                    <button
                      onClick={() => openEditModal(barber)}
                      className="border-2 border-[#1A1A1A] bg-white text-[#1A1A1A] px-4 py-2 text-xs font-black uppercase tracking-wider hover:bg-[#1A1A1A] hover:text-white transition-colors cursor-pointer"
                    >
                      DÜZENLE
                    </button>

                    <button
                      onClick={() => setBarberToDelete(barber)}
                      className="border-2 border-red-600 bg-white text-red-600 px-4 py-2 text-xs font-black uppercase tracking-wider hover:bg-red-600 hover:text-white transition-colors cursor-pointer"
                    >
                      SİL
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}

        <p className="text-xs text-gray-400 font-medium mt-6">
          Anahtar kapalı = Pasif. Pasif çalışanlar müşteri sayfasındaki USTA SEÇ listesinde görünmez.
        </p>
      </div>

      {/* ÇALIŞAN EKLE / DÜZENLE MODALI */}
      {isFormModalOpen && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center z-50 p-4 backdrop-blur-sm">
          <div className="bg-[#F5F4EF] border-4 border-[#1A1A1A] p-5 sm:p-8 max-w-md w-full max-h-[90dvh] overflow-y-auto shadow-[4px_4px_0px_0px_rgba(26,26,26,1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,1)]">
            <h3 className="text-2xl font-black uppercase tracking-tighter mb-6 text-[#1A1A1A]">
              {editingBarber ? 'ÇALIŞAN DÜZENLE' : 'YENİ ÇALIŞAN EKLE'}
            </h3>

            <form onSubmit={handleFormSubmit} className="space-y-4">
              {formError && (
                <div className="bg-red-100 border-2 border-red-600 text-red-700 p-3 text-xs font-bold uppercase tracking-wide">
                  {formError}
                </div>
              )}

              <div>
                <label className="block text-sm font-bold mb-1">Ad / Usta Adı *</label>
                <input
                  type="text"
                  value={formName}
                  onChange={(e) => setFormName(e.target.value)}
                  placeholder="Örn. Armin"
                  className="w-full border border-gray-300 p-3 text-base bg-white outline-none focus:border-[#1A1A1A]"
                  required
                />
              </div>

              <div>
                <label className="block text-sm font-bold mb-1">Telefon</label>
                <input
                  type="tel"
                  value={formPhone}
                  onChange={(e) => {
                    setFormPhone(e.target.value);
                    setFormError(null);
                  }}
                  placeholder="05XX XXX XX XX"
                  className="w-full border border-gray-300 p-3 text-base bg-white outline-none focus:border-[#1A1A1A]"
                />
              </div>

              <div>
                <label className="block text-sm font-bold mb-1">Uzmanlık</label>
                <input
                  type="text"
                  value={formSpecialty}
                  onChange={(e) => setFormSpecialty(e.target.value)}
                  placeholder="Örn. Saç / Sakal, Fade"
                  className="w-full border border-gray-300 p-3 text-base bg-white outline-none focus:border-[#1A1A1A]"
                />
              </div>

              {!editingBarber && (
                <>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-bold mb-1">Mesai Başlangıç</label>
                      <input
                        type="time"
                        value={formStart}
                        onChange={(e) => setFormStart(e.target.value)}
                        className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                        required
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-bold mb-1">Mesai Bitiş</label>
                      <input
                        type="time"
                        value={formEnd}
                        onChange={(e) => setFormEnd(e.target.value)}
                        className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                        required
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-bold mb-1">Slot Süresi (dk)</label>
                      <input
                        type="number"
                        min={5}
                        value={formDuration}
                        onChange={(e) => setFormDuration(e.target.value)}
                        className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                        required
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-bold mb-1">Haftalık İzin Günü</label>
                      <select
                        value={formDayOff}
                        onChange={(e) => setFormDayOff(e.target.value)}
                        className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                      >
                        <option value="">Yok</option>
                        {DAY_OPTIONS.map((d) => (
                          <option key={d} value={d}>
                            {DAY_LABELS[d]}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>
                </>
              )}

              <div className="flex gap-3 pt-4">
                <button
                  type="button"
                  onClick={() => setIsFormModalOpen(false)}
                  className="flex-1 border-2 border-[#1A1A1A] bg-white py-3 font-bold uppercase cursor-pointer"
                >
                  Vazgeç
                </button>
                <button
                  type="submit"
                  disabled={isSavingForm}
                  className="flex-1 bg-[#1A1A1A] text-white py-3 font-bold uppercase hover:bg-black disabled:opacity-50 cursor-pointer"
                >
                  {isSavingForm ? 'Kaydediliyor...' : 'Kaydet'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* SAATLER / İZİN MODALI */}
      {scheduleBarber && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center z-50 p-4 backdrop-blur-sm">
          <div className="bg-[#F5F4EF] border-4 border-[#1A1A1A] p-5 sm:p-8 max-w-lg w-full max-h-[90dvh] overflow-y-auto shadow-[4px_4px_0px_0px_rgba(26,26,26,1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,1)]">
            <h3 className="text-xl sm:text-2xl font-black uppercase tracking-tighter mb-1 text-[#1A1A1A]">
              SAATLER & İZİN — {scheduleBarber.name}
            </h3>
            <p className="text-xs font-bold text-gray-500 uppercase mb-6">
              Varsayılan mesai düzenini veya tarih aralıklı iznini yönetin.
            </p>

            <form onSubmit={handleScheduleFormSubmit} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">Başlangıç</label>
                  <input
                    type="time"
                    value={schedStart}
                    onChange={(e) => setSchedStart(e.target.value)}
                    className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                    required
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Bitiş</label>
                  <input
                    type="time"
                    value={schedEnd}
                    onChange={(e) => setSchedEnd(e.target.value)}
                    className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                    required
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Süre (dk)</label>
                  <input
                    type="number"
                    min={5}
                    value={schedDuration}
                    onChange={(e) => setSchedDuration(e.target.value)}
                    className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                    required
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-bold mb-1">Haftalık Sabit İzin Günü</label>
                <select
                  value={schedDayOff}
                  onChange={(e) => setSchedDayOff(e.target.value)}
                  className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                >
                  <option value="">Yok (Her gün çalışır)</option>
                  {DAY_OPTIONS.map((d) => (
                    <option key={d} value={d}>
                      {DAY_LABELS[d]}
                    </option>
                  ))}
                </select>
              </div>

              <div className="border-t border-gray-300 pt-4">
                <div className="flex items-center justify-between mb-2">
                  <label className="text-xs font-black uppercase tracking-wider text-amber-700">
                    Tarih Aralıklı İzin (Opsiyonel)
                  </label>
                  {(leaveStart || leaveEnd) && (
                    <button
                      type="button"
                      onClick={() => {
                        setLeaveStart('');
                        setLeaveEnd('');
                        setConflictWarning(null);
                      }}
                      className="text-xs font-bold text-red-600 underline cursor-pointer"
                    >
                      İzni Temizle
                    </button>
                  )}
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">İzin Başlangıç</label>
                    <input
                      type="date"
                      value={leaveStart}
                      onChange={(e) => {
                        setLeaveStart(e.target.value);
                        setConflictWarning(null);
                      }}
                      className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">İzin Bitiş</label>
                    <input
                      type="date"
                      value={leaveEnd}
                      onChange={(e) => {
                        setLeaveEnd(e.target.value);
                        setConflictWarning(null);
                      }}
                      className="w-full min-w-0 border border-gray-300 p-2.5 text-base bg-white"
                    />
                  </div>
                </div>
              </div>

              {conflictWarning && (
                <div className="bg-red-100 border-2 border-red-600 p-4 text-xs font-bold text-red-800 space-y-3">
                  <p>{conflictWarning}</p>
                  <button
                    type="button"
                    disabled={isSavingSchedule}
                    onClick={() => submitSchedule(true)}
                    className="w-full bg-red-600 text-white py-2.5 font-black uppercase tracking-wider hover:bg-red-700 cursor-pointer"
                  >
                    Randevuları İptal Et ve İzni Kaydet
                  </button>
                </div>
              )}

              <div className="flex gap-3 pt-4">
                <button
                  type="button"
                  onClick={() => setScheduleBarber(null)}
                  className="flex-1 border-2 border-[#1A1A1A] bg-white py-3 font-bold uppercase cursor-pointer"
                >
                  Vazgeç
                </button>
                <button
                  type="submit"
                  disabled={isSavingSchedule}
                  className="flex-1 bg-[#1A1A1A] text-white py-3 font-bold uppercase hover:bg-black disabled:opacity-50 cursor-pointer"
                >
                  {isSavingSchedule ? 'Kaydediliyor...' : 'Kaydet'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* SİLME ONAY MODALI */}
      {barberToDelete && (
        <div className="fixed inset-0 bg-black/70 flex items-center justify-center z-50 p-4 backdrop-blur-sm">
          <div className="bg-[#F5F4EF] border-4 border-[#1A1A1A] p-5 sm:p-8 max-w-md w-full max-h-[90dvh] overflow-y-auto shadow-[4px_4px_0px_0px_rgba(26,26,26,1)] sm:shadow-[8px_8px_0px_0px_rgba(26,26,26,1)]">
            <div className="bg-red-100 border-2 border-red-600 p-4 mb-6">
              <h3 className="text-2xl font-black uppercase tracking-tighter text-red-600 mb-1">
                ÇALIŞANI SİL
              </h3>
              <p className="text-red-800 font-bold text-xs uppercase tracking-wide">
                {barberToDelete.name} adlı çalışan listeden kaldırılacak.
                {(barberToDelete.futureActiveAppointments ?? 0) > 0
                  ? ` İleri tarihli ${barberToDelete.futureActiveAppointments} aktif randevu otomatik iptal edilecek ve boş slotları temizlenecektir.`
                  : ' İleri tarihli boş slotları temizlenecektir.'}
              </p>
            </div>

            <div className="flex gap-4">
              <button
                onClick={() => setBarberToDelete(null)}
                disabled={isDeleting}
                className="flex-1 border-2 border-[#1A1A1A] bg-white py-3 font-bold uppercase cursor-pointer"
              >
                Vazgeç
              </button>
              <button
                onClick={confirmDeleteBarber}
                disabled={isDeleting}
                className="flex-1 border-2 border-red-600 bg-red-600 text-white py-3 font-bold uppercase hover:bg-red-700 cursor-pointer disabled:opacity-50"
              >
                {isDeleting ? 'Siliniyor...' : 'Evet, Sil'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}