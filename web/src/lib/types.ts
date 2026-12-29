export type Me = {
  id: string;
  email: string;
  displayName: string;
  timezone: string;
  status: string;
  version: number;
  roles: string[];
  permissions: string[];
  teacherId: string | null;
  studentId: string | null;
};

export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type Student = {
  id: string;
  fullName: string;
  contactEmail?: string | null;
  phone?: string | null;
  timezone: string;
  active: boolean;
  version: number;
  userId?: string | null;
};

export type Group = {
  id: string;
  name: string;
  modality: string;
  capacity: number;
  timezone: string;
  meetingUrl?: string | null;
  sharedNotice?: string | null;
  privateNotes?: string | null;
  active: boolean;
  version: number;
};

export type SessionItem = {
  id: string;
  groupId: string;
  startsAt: string;
  endsAt: string;
  status: string;
  timezone: string;
  meetingUrl?: string | null;
  sharedNotes?: string | null;
  version: number;
  participants?: Participant[];
  myParticipation?: Participant;
};

export type Participant = {
  id: string;
  studentId?: string;
  studentName?: string;
  attendance?: string;
  billingKind?: string;
  version?: number;
};

export type Statement = {
  id: string;
  studentId: string;
  period: string;
  currency: string;
  status: string;
  dueDate?: string;
  issuedTotal?: string;
  adjustedTotal?: string;
  paid?: string;
  debt?: string;
  paymentStatus?: string;
  overdue?: boolean;
};

export type Payment = {
  id: string;
  studentId: string;
  amount: string;
  currency: string;
  paidAt: string;
  method: string;
  status: string;
  available?: string;
};

export type Makeup = {
  id: string;
  studentId: string;
  durationMinutes: number;
  status: string;
};
