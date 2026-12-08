export type DayOfWeek =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

export interface Shop {
  id: number;
  name: string;
  slug: string;
  phone: string;
  address: string;
  coverImageUrl?: string | null;
  active: boolean;
}

export interface Barber {
  id: number;
  name: string;
  phone?: string | null;
  specialty?: string | null;
  defaultStartTime: string;
  defaultEndTime: string;
  defaultSlotDuration: number;
  dayOff?: DayOfWeek | null;
  leaveStartDate?: string | null;
  leaveEndDate?: string | null;
  active: boolean;
  onLeaveToday?: boolean;
  futureActiveAppointments?: number;
}

export interface TimeSlot {
  id: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  booked: boolean;
  active: boolean;
  shop?: Shop;
  barber?: Barber;
}