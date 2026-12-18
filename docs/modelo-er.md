# Modelo de datos

Las claves primarias son UUID. Las vigencias de horario, tarifa y configuración de cobro son rangos semiabiertos `[desde, hasta)`. El dinero es `numeric(14,2)`. Las tarifas y la tasa de cambio son `numeric(18,6)`. Las fechas de instante son `timestamptz` en UTC.

```mermaid
erDiagram
  users ||--o{ user_roles : tiene
  roles ||--o{ user_roles : asigna
  roles ||--o{ role_permissions : concede
  permissions ||--o{ role_permissions : concede
  users ||--o{ refresh_sessions : renueva
  users ||--o{ account_tokens : invita
  users ||--o| teachers : perfil
  users ||--o| students : portal
  teachers ||--o{ students : crea
  teachers ||--o{ teaching_groups : dicta
  teaching_groups ||--o{ enrollments : matricula
  students ||--o{ enrollments : cursa
  enrollments ||--o{ enrollment_rates : tarifa
  teachers ||--o{ student_billing_settings : cobra
  students ||--o{ student_billing_settings : acuerda
  teaching_groups ||--o{ schedule_versions : horario
  schedule_versions ||--o{ schedule_rules : reglas
  teaching_groups ||--o{ generation_batches : mes
  teachers ||--o{ teacher_blocks : bloquea
  teaching_groups ||--o{ class_sessions : sesion
  class_sessions ||--o{ session_participations : asiento
  enrollments ||--o{ session_participations : regular
  session_participations ||--o| makeup_entitlements : origina
  makeup_entitlements ||--o{ session_participations : recupera
  session_participations ||--o{ change_requests : solicita
  class_sessions ||--o{ session_events : historia
  session_participations ||--o| class_charges : cargo
  class_charges ||--o| class_charge_documents : documento
  monthly_statements ||--o{ statement_items : linea
  class_charges ||--o{ statement_items : clase
  monthly_statements ||--o{ statement_adjustments : ajuste
  students ||--o{ payments : paga
  payments ||--o{ payment_allocations : imputa
  monthly_statements ||--o{ payment_allocations : recibe
  users ||--o{ audit_events : audita
  users ||--o{ idempotency_records : repite
```

## Diccionario breve

| Tabla | Qué guarda |
| --- | --- |
| users, roles, permissions | Cuenta, roles ADMIN/TEACHER/STUDENT y permisos. `security_version` invalida access tokens. |
| refresh_sessions | Refresh opaco, solo el hash SHA-256, familia y rotación. |
| account_tokens | Invitación y restablecimiento, solo el hash, un uso. |
| teachers | Una instalación tiene un perfil docente. El arranque crea ADMIN y TEACHER sobre esa fila. |
| students | Ficha del alumno. El usuario del portal es opcional y no elige rol. |
| teaching_groups, enrollments, enrollment_rates | Grupo individual o grupal, matrícula con vigencia y tarifa histórica por alumno. |
| student_billing_settings | Moneda, medio de pago y comisión mensual vigentes. |
| schedule_versions, schedule_rules | Horario semanal con zona, umbral de aviso y vigencia. No reescribe clases ya creadas. |
| generation_batches | Un mes confirmado por grupo, con huella de las entradas. |
| teacher_blocks | Intervalos en los que la profesora no está disponible. |
| class_sessions | Sesión compartida. El cupo, la zona y el umbral quedan congelados. |
| session_participations | Asistencia, cancelación y cobro de cada alumno. Cancelar uno no cancela a los demás. |
| makeup_entitlements | Derecho de recuperación, con la duración original. Un asiento activo por derecho. |
| change_requests | Pedido del alumno. No mueve ni cancela la clase. |
| class_charges | Cargo de clase regular. La recuperación no crea otro. |
| class_charge_documents | Un cargo queda documentado por una línea CLASS o por un ajuste vinculado, no por ambos. |
| monthly_statements, statement_items, statement_adjustments | Liquidación por profesora, alumno, mes y moneda. |
| payments, payment_allocations | Pagos y su aplicación. APPLY suma; REVERSE resta. Las monedas no se mezclan. |
| audit_events, idempotency_records | Auditoría y clave de idempotencia por actor y ruta. El éxito se guarda; el fallo no consume la clave. |
