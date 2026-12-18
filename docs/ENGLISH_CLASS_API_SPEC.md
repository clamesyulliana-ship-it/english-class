# English Class — Especificación del backend

Versión 0.1 · 17 de diciembre de 2026 · Documento para implementar con Cursor.

## 1. Objetivo y decisiones confirmadas

Crear una API REST para una profesora online que administra alumnos, clases individuales y grupales, horarios variables, recuperaciones y cobros mensuales anticipados. Primero se construirá y validará el backend con PostgreSQL; luego un frontend React con TypeScript consumirá el contrato OpenAPI.

Decisiones confirmadas por Yulliana:

- Backend Java con Spring Boot.
- Primera instalación para una sola profesora. Debe permitir clases individuales y grupales.
- Cada alumno paga las clases previstas para el mes, del día 1 al 5.
- Una cancelación con suficiente aviso permite recuperar la clase, manteniendo el pago original.
- Una cancelación cerca de la hora se cobra y no genera recuperación.
- La frecuencia y los días pueden variar por alumno y período.

Supuestos iniciales, que deben figurar como configuraciones o decisiones pendientes:

- Aviso temprano: al menos 24 horas antes del inicio; tardío: menos de 24 horas. La igualdad exacta de 24 horas es una propuesta, no una regla confirmada.
- Recuperaciones sin vencimiento automático en el MVP.
- Una cancelación de la profesora genera recuperación, cualquiera sea la anticipación. No se penaliza al alumno por ella.
- Las emergencias se resuelven manualmente por la profesora y requieren un motivo; no se interpretan como una exoneración automática.
- Los grupos tienen calendario común. Un alumno con otros días pertenece a otro grupo o a una modalidad individual adicional.
- Se cobra por hora y la duración puede variar; el Excel muestra precio por hora. Confirmar si existen tarifas por clase, paquetes o cuotas fijas antes de agregar esas modalidades.
- Altas a mitad de mes: se cobran las clases efectivamente programadas desde el alta, con vencimiento explícito acordado por la profesora. No se inventa un recargo por ingresar después del día 5.

Estos supuestos permiten implementar y probar el MVP. Deben quedar documentados y ser visibles al configurar el sistema; no bloquear el desarrollo por decisiones técnicas rutinarias.

## 2. Qué aporta el Excel

Fuente: archivo adjunto `Yulliana Clames 2026.xlsx`, hoja `Hoja1`.

| Evidencia observada | Necesidad del sistema |
| --- | --- |
| Alumna identificada; archivo anual con columnas por mes | Perfil de alumno y consulta mensual/anual |
| Horario martes/jueves, 10 a 11 | Calendario recurrente con fechas de vigencia y duración |
| Precio por hora; referencias en USD y EUR | Tarifas por alumno, moneda explícita y valores históricos |
| Transferencia en UYU y comisión mencionada en EUR | Método de pago, comisión mensual explícita y eventual conversión manual |
| Abono del 1 al 5 | Liquidación anticipada y vencimiento mensual |
| Clases realizadas, cancelaciones con más/menos de 24 horas, emergencia | Asistencia, cancelación, anticipación y resolución |
| Pendiente de reagendar, cambio de hora y relación de fechas | Recuperaciones e historial de modificaciones |
| A favor; cantidades como `7(+1)` y `7(+3)` | Separar clases del mes, recuperaciones y dinero disponible |
| Total mensual y fecha de recibo | Liquidaciones, pagos y conciliación |
| Aula online y avisos | Enlace de reunión restringido y notas compartidas |

Limitaciones de la evidencia: la extracción de texto no permite verificar los colores asociados a las fechas. La leyenda lateral no significa que la fecha ubicada en la misma fila tenga ese estado. `7(+1)` y `7(+3)` requieren validación antes de convertirlos en registros. Hay importes que no se explican únicamente con una multiplicación uniforme de tarifa y cantidad: conservar el dato histórico y conciliarlo, sin reemplazarlo silenciosamente por una fórmula.

El MVP no incluye importar automáticamente este Excel. Se utiliza para descubrir requisitos. La importación futura debe tener vista previa, mapeo confirmado y un reporte de diferencias. No copiar cuentas bancarias, teléfonos, datos de reuniones ni datos reales de estudiantes a seeds, pruebas, documentación pública o logs.

## 3. Stack y arquitectura

Propuesta: Java 21, una versión estable y mantenida de Spring Boot compatible con ese JDK, Spring MVC, Spring Security, Spring Data JPA, Bean Validation, PostgreSQL 17 o una versión soportada compatible, Flyway y Maven Wrapper. Fijar versiones concretas al iniciar y documentarlas; no usar SNAPSHOT, RC ni etiquetas Docker `latest`.

Usar springdoc/OpenAPI compatible con la versión elegida de Spring Boot. Tests con JUnit y Testcontainers usando PostgreSQL real. Dockerfile y Docker Compose para API y base de datos. Para desarrollo, adaptador de correo local que no envíe correos reales.

Un monolito modular: un proceso de API, una base de datos, una aplicación desplegable. Organización por funcionalidad:

| Módulo | Responsabilidad |
| --- | --- |
| identity | Usuarios, roles, permisos, invitaciones, JWT, sesiones y contraseñas |
| students | Perfiles, datos de contacto y vinculación con una cuenta |
| teaching | Profesora, grupos, matrículas y condiciones comerciales |
| scheduling | Horarios vigentes, calendario, clases, bloqueos y participantes |
| attendance | Asistencia, cancelaciones y recuperaciones |
| billing | Liquidaciones, ajustes, pagos e imputaciones |
| reporting | Resúmenes mensuales y anuales |
| shared | Errores, reloj, auditoría, paginación y utilidades mínimas |

Dentro de cada módulo, separar API/DTO, casos de uso, dominio y persistencia cuando aporte claridad. Controladores finos, transacciones en servicios, entidades JPA fuera de las respuestas HTTP, consultas paginadas y carga explícita de datos. Desactivar Open Session in View. No crear repositorios genéricos, microservicios, Kafka, CQRS, Kubernetes ni un framework propio.

Java se abre como proyecto Maven en Cursor o IntelliJ IDEA. Rider es un IDE de .NET y no es la elección propuesta para este backend. React pertenece a la etapa posterior.

## 4. Modelo de acceso

Roles iniciales: `ADMIN`, `TEACHER`, `STUDENT`. La profesora puede tener `ADMIN` y `TEACHER`; un mismo usuario puede tener varios roles. Una ficha de alumno puede existir sin acceso al portal.

| Acción | ADMIN | TEACHER | STUDENT |
| --- | --- | --- | --- |
| Administrar cuentas y roles | Sí | No | No |
| Administrar grupos, alumnos y matrículas | Sí | Sus grupos y alumnos | No |
| Crear calendario y cambiar horarios | Sí | Sus grupos | No |
| Consultar clases y enlace del aula | Sí | Sus grupos | Solo clases en las que participa |
| Ver nombres de compañeros o tarifas ajenas | Sí | Sus grupos | No |
| Marcar asistencia y resolver emergencias | Sí | Sus clases | No |
| Cancelar participación | Sí | Sus clases | Solo su participación |
| Crear solicitudes de cambio | Sí | Sus clases | Solo las propias |
| Asignar y completar recuperaciones | Sí | Sus alumnos | Consultar y solicitar |
| Emitir liquidaciones y registrar pagos | Sí | Sus alumnos | No |
| Consultar importes, pagos y saldo | Sí | Sus alumnos | Solo los propios |
| Ver notas privadas de la profesora | Sí | Propias | No |

Permisos funcionales en un catálogo: `users.manage`, `roles.assign`, `students.manage`, `groups.manage`, `enrollments.manage`, `schedule.manage`, `attendance.manage`, `billing.manage`, `reports.read`, `portal.read`, `participation.cancel.own`, `change_requests.create.own`.

Seeds fijos para permisos y asignación de permisos a roles. Sin editor dinámico de permisos en el MVP. El rol permite ejecutar la operación y la relación con el recurso determina sobre qué registros puede ejecutarse. Un UUID recibido en la URL no demuestra propiedad. Consultas, filtros, exportaciones y relaciones anidadas deben aplicar el mismo alcance. Usar DTO diferentes para profesora y alumno; nunca filtrar datos privados solamente en React.

Solo ADMIN asigna roles; TEACHER invita alumnos exclusivamente como STUDENT dentro de su propio alcance. El backend deriva el studentId de la cuenta para las rutas `/me` y no lo toma de un cuerpo manipulable. Un cambio de rol o desactivación invalida sesiones existentes. Proteger al último administrador activo.

## 5. Modelo relacional PostgreSQL

Convenciones: UUID como PK; nombres `snake_case`; instantes en `timestamptz`; `date` para fechas civiles; `numeric` y BigDecimal para dinero. No usar `float`, `double` o PostgreSQL `money`. Importes monetarios en `numeric(14,2)`, tarifa horaria y cambio en `numeric(18,6)`. Redondeo HALF_UP por línea a dos decimales; sumar las líneas redondeadas. Monedas iniciales EUR, USD y UYU, validadas explícitamente.

Entidades mutables: `created_at`, `updated_at` y `version` para optimistic locking. Estados y tipos con varchar y CHECK o catálogos controlados. Las tablas históricas y financieras no se eliminan físicamente. Las relaciones financieras usan FK RESTRICT, no cascadas de borrado.

### 5.1 Identidad

| Tabla | Campos principales y restricciones |
| --- | --- |
| `users` | id, normalized_email UNIQUE, password_hash, display_name, timezone IANA, status INVITED/ACTIVE/DISABLED, security_version |
| `roles` | id, code UNIQUE, description |
| `permissions` | id, code UNIQUE, description |
| `user_roles` | user_id, role_id; PK compuesta |
| `role_permissions` | role_id, permission_id; PK compuesta |
| `refresh_sessions` | id, user_id, family_id, token_hash UNIQUE, expires_at, consumed_at, revoked_at, replacement_id; nunca guardar token sin hash |
| `account_tokens` | id, user_id, purpose INVITATION/PASSWORD_RESET, token_hash UNIQUE, expires_at, used_at, created_by; uso único |

La asignación de una invitación a una ficha de alumno debe validarse y persistirse antes de enviarla, usando `students.user_id`. Una invitación no permite vincularse a otra ficha ni elegir un rol desde el formulario público.

### 5.2 Personas y enseñanza

| Tabla | Campos principales y restricciones |
| --- | --- |
| `teachers` | id, user_id UNIQUE NOT NULL, display_name, timezone, active |
| `students` | id, user_id UNIQUE NULL, created_by_teacher_id, full_name, contact_email, phone NULL, timezone, active; email de contacto no necesariamente único |
| `teaching_groups` | id, teacher_id, name, modality INDIVIDUAL/GROUP, capacity > 0, timezone IANA, meeting_url, shared_notice, private_notes, active; modalidad individual exige capacity=1 |
| `enrollments` | id, group_id, student_id, valid_from, valid_to exclusive NULL, status ACTIVE/PAUSED/ENDED, private_notes; no intervalos solapados para el mismo grupo/alumno |
| `enrollment_rates` | id, enrollment_id, valid_from, valid_to exclusive NULL, hourly_rate >= 0, currency; no vigencias solapadas para una matrícula |
| `student_billing_settings` | id, teacher_id, student_id, currency, valid_from, valid_to, payment_method, monthly_fee >= 0; períodos no solapados por profesora/alumno/moneda |

`monthly_fee` es una comisión fija por liquidación mensual en esa moneda, no un recargo por clase. Su valor por defecto es cero. La mención de €5 en el Excel no debe convertirse en comisión global de todos los alumnos. Si varias condiciones están vigentes en un mes, tomar para la comisión la vigente el primer día del mes o la del alta, y mostrarla en la vista previa. No cobrar comisión cuando no hay cargos de clases salvo ajuste explícito aprobado.

No almacenar `classes_per_week` como fuente independiente: se deriva de las reglas de calendario. No poner precio, grupo o días de clase directamente en `users`.

Una profesora puede administrar una ficha que creó aunque todavía no tenga matrícula. Las demás fichas se alcanzan mediante sus matrículas con esa profesora. En esta instalación existe una sola profesora; no exponer un CRUD público de profesoras ni prometer aislamiento multi-tenant.

Cambiar una tarifa crea una nueva vigencia y cierra la anterior; no modifica clases o cargos ya creados. En el MVP la pausa de una matrícula no se programa a futuro: bloquea generación nueva; las clases existentes requieren revisión explícita. Para una pausa con fechas, cerrar un intervalo y crear otro posterior. Nunca inferir que el pago o la asistencia cambia por desactivar un perfil.

### 5.3 Calendario y asistencia

| Tabla | Campos principales y restricciones |
| --- | --- |
| `schedule_versions` | id, group_id, valid_from, valid_to exclusive NULL, timezone IANA, cancellation_notice_hours >= 0, created_by; no vigencias solapadas por grupo |
| `schedule_rules` | id, schedule_version_id, weekday ISO 1..7, local_start_time, duration_minutes > 0; varias reglas por semana |
| `generation_batches` | id, group_id, period DATE primer día del mes, input_fingerprint, confirmed_input_snapshot, confirmed_at; UNIQUE(group_id,period); constancia de generación confirmada |
| `teacher_blocks` | id, teacher_id, starts_at, ends_at, reason; fin posterior al inicio; vacaciones/no disponibilidad |
| `class_sessions` | id, group_id, teacher_id, starts_at, ends_at, timezone_snapshot, status SCHEDULED/COMPLETED/CANCELLED, capacity_snapshot, meeting_url_override NULL, source_rule_id NULL, source_local_date NULL, cancellation_notice_hours_snapshot, shared_notes, private_notes, version |
| `session_participations` | id, session_id, enrollment_id NULL solo para MAKEUP, student_id, attendance EXPECTED/ATTENDED/NO_SHOW/CANCELLED, cancellation_at NULL, cancellation_actor NULL, cancellation_timing EARLY/LATE NULL, cancellation_reason NULL, billing_kind REGULAR/MAKEUP, makeup_entitlement_id NULL, version; UNIQUE(session_id,student_id) |
| `makeup_entitlements` | id, source_participation_id UNIQUE, student_id, teacher_id, status OPEN/RESERVED/FULFILLED/FORFEITED, resolved_at NULL, resolution_reason NULL, version |
| `change_requests` | id, participation_id, requested_by, type RESCHEDULE/EMERGENCY, proposed_starts_at NULL, status OPEN/APPROVED/REJECTED/WITHDRAWN, reason, decided_by, decided_at; una solicitud abierta del mismo tipo por participación |
| `session_events` | id, session_id, participation_id NULL, event_type, actor_id, occurred_at, before_data, after_data, reason; historial append-only limitado a datos del dominio |

Un grupo produce una sesión real con una participación por alumno. No crear una sesión duplicada por cada alumno del grupo. La tabla de participaciones permite que una persona asista y otra cancele sin cancelar toda la clase.

Cada sesión generada tiene UNIQUE(source_rule_id,source_local_date) cuando la regla no es NULL. Guardar la fecha original aunque después se cambie la hora o el día: regenerar un mes nunca recrea la fecha anterior. Las sesiones manuales tienen ambos campos de origen NULL. Cada participación MAKEUP debe tener un entitlement; REGULAR no lo tiene. Un índice único parcial impide más de una participación de recuperación activa EXPECTED/ATTENDED/NO_SHOW por entitlement.

En una participación REGULAR, matrícula, alumno y grupo deben coincidir y enrollment_id es obligatorio. En MAKEUP, el alumno y la profesora provienen del derecho; no hace falta una matrícula de pago en el grupo destino y se permite enrollment_id NULL. source_participation_id de un derecho siempre apunta a la participación REGULAR original; recuperar una recuperación reutiliza ese derecho.

La membresía vigente determina participantes al generar, no al consultar el pasado. Una baja no borra participantes históricos. Agregar alumnos a sesiones futuras existentes es una operación explícita, con vista previa, capacidad, tarifa vigente, posibles cargos y revisión de liquidaciones emitidas.

### 5.4 Cobros

| Tabla | Campos principales y restricciones |
| --- | --- |
| `class_charges` | id, participation_id UNIQUE, teacher_id, student_id, billing_period DATE primer día de mes, hourly_rate_snapshot, duration_minutes_snapshot, amount >= 0, currency, created_at; solo participaciones REGULAR |
| `monthly_statements` | id, teacher_id, student_id, billing_period, currency, status DRAFT/ISSUED/VOID, due_date, issued_at, version; UNIQUE(teacher_id,student_id,billing_period,currency) |
| `statement_items` | id, statement_id, kind CLASS/FEE/ADJUSTMENT, class_charge_id NULL, description, amount signed, snapshot_data; cargo de clase UNIQUE global; otras líneas sin class_charge_id |
| `statement_adjustments` | id, statement_id, class_charge_id NULL UNIQUE, amount signed, reason NOT NULL, created_by, created_at, reverses_adjustment_id NULL UNIQUE; correcciones posteriores a emisión, append-only |
| `payments` | id, teacher_id, student_id, amount > 0, currency, paid_at, method, external_reference NULL, original_amount NULL, original_currency NULL, exchange_rate NULL, status RECORDED/VOID, void_reason NULL, created_by |
| `payment_allocations` | id, payment_id, statement_id, kind APPLY/REVERSE, amount signed, reverses_allocation_id NULL UNIQUE, created_by, created_at; APPLY positivo; REVERSE negativo por el total de la imputación original |

`class_charges` conserva el precio y mes de cobro originales, incluso si una clase se recupera o se mueve a otro mes. Una recuperación no crea otro `class_charge`. El costo de una clase grupal es por alumno, no un total compartido que se divide automáticamente. Cada matrícula puede tener su propia tarifa.

Una liquidación reúne cargos de un alumno con la profesora en un mes y moneda, aunque pertenezca a más de un grupo. Si tiene cargos EUR y USD habrá dos liquidaciones; nunca sumar monedas distintas.

La línea CLASS debe pertenecer al mismo alumno, profesora, moneda y período que la liquidación. Las relaciones redundantes de identidad deben validarse transaccionalmente y, cuando sea viable, mediante FK compuestas. No aceptar importes totales calculados por el frontend. Permitir descuentos o ajustes justificados dentro del borrador; al emitir, las líneas y snapshots quedan congelados.

Un cargo puede documentarse mediante una línea CLASS o un ajuste de débito vinculado, nunca mediante ambos. Bloquear class_charges y verificar ambas tablas en la misma transacción antes de vincularlo. Las restricciones UNIQUE de cada tabla por separado no garantizan esa exclusión entre tablas. Revertir un ajuste vinculado conserva el vínculo original y utiliza reverses_adjustment_id, sin crear otra vinculación al mismo cargo.

Después de emitir solo se permiten ajustes append-only, no modificar las líneas originales. El total ajustado no puede ser negativo. Si un ajuste reduce una deuda ya pagada, revertir las imputaciones afectadas y reaplicar solo lo necesario en la misma transacción; el excedente queda como dinero recibido sin imputar, disponible para otro mes. Mostrar esa redistribución en el resultado y en la auditoría. No borrar imputaciones; una reversión apunta a una APPLY previa no revertida y tiene exactamente su importe negativo. Si hace falta una reversión parcial, revertir la imputación completa y crear una nueva APPLY por el remanente.

El estado de pago se deriva: UNPAID, PARTIALLY_PAID, PAID. El atraso se deriva cuando hoy, en la zona de la profesora, es posterior a due_date y queda deuda. No guardar `is_paid` ni un saldo editable en el alumno.

Fórmulas:

- Cargo de clase = round(tarifa horaria × minutos / 60, 2).
- Total emitido = suma de líneas congeladas.
- Total ajustado = total emitido + suma de ajustes.
- Pagado imputado = suma signed de imputaciones no anuladas del pago.
- Deuda = total ajustado − pagado imputado; nunca negativa.
- Disponible del pago = monto registrado − suma signed de todas sus imputaciones; nunca negativo.
- Saldo monetario a favor = pagos vigentes sin imputar, separado por moneda.
- Recuperaciones pendientes = derechos OPEN/RESERVED, expresados como clases y minutos. No son un saldo monetario.

Se permiten pagos parciales y un pago puede cubrir varios meses del mismo alumno, profesora y moneda. También se permiten anticipos sin liquidación. Para anular un pago primero revertir todas sus imputaciones en la misma transacción; luego marcarlo VOID con motivo. No hay cobro con tarjeta, pasarela bancaria, devoluciones de dinero ni facturación fiscal en el MVP: son registros internos de transferencias recibidas.

Para transferencias en otra moneda: registrar original_amount, original_currency y una tasa manual expresada como unidades de moneda de liquidación por unidad de moneda original. Calcular amount = round(original_amount × exchange_rate, 2). La profesora confirma la conversión; no se usa el símbolo aproximado del Excel como cotización. Los tres campos de conversión deben estar todos presentes o todos ausentes; si no hay conversión, la moneda del pago coincide con la liquidación.

### 5.5 Auditoría y restricciones operativas

`audit_events`: id, actor_id, action, entity_type, entity_id, occurred_at, correlation_id, changed_fields y reason. Registrar cambios de roles, horarios, cancelaciones, excepciones, emisión, ajustes, pagos y reversiones. No guardar contraseñas, JWT, tokens de invitación, datos bancarios completos ni enlaces con claves.

Índices mínimos: todas las FK usadas en consultas; sesiones por profesora/inicio y grupo/inicio; participaciones por alumno/sesión; matrículas por grupo/vigencia y alumno; recuperaciones por alumno/estado; cargos por alumno/período; liquidaciones por alumno/período y profesora/vencimiento; pagos por alumno/fecha; tokens por hash/expiración.

Usar exclusiones GiST con `btree_gist` para evitar vigencias solapadas y sesiones superpuestas de la misma profesora mediante `tstzrange(starts_at,ends_at,'[)')`, exceptuando sesiones CANCELLED. Una clase que termina a las 11 permite otra que empieza a las 11. La exclusión no sustituye la validación de bloqueos.

El solapamiento por alumno depende de la relación participación/sesión. Resolverlo con locks transaccionales por recurso y consulta de intervalos. Todas las operaciones de crear sesión, añadir participante, mover sesión, recuperar y cancelar deben usar la misma estrategia de locks ordenados por tipo/UUID para profesora y alumnos afectados. Validar después de tomar los locks. Incluir `teacher_blocks` en esa estrategia. No hacer únicamente `exists()` y luego `insert()` sin protección de concurrencia.

Bloquear sesión para validar cupo y agregar participantes. Bloquear pago y liquidación para imputar/revertir; los límites de sumas entre filas requieren transacción y locks, no un CHECK con una subconsulta. Validar que matrícula, grupo, profesora, alumno y recuperación pertenezcan al mismo alcance.

## 6. Reglas de negocio

### 6.1 Generar un mes

1. Recibir grupo, mes y modo PREVIEW o CONFIRM. Expandir todas las versiones de horario vigentes en ese mes, incluyendo un cambio a mitad de mes.
2. Usar el día y hora local de la regla y su zona IANA. Convertir cada ocurrencia a un instante UTC. No usar un offset fijo como UTC-3 o UTC+1 para la recurrencia.
3. Resolver horario de verano: si una hora local no existe o es ambigua, devolver conflicto visible para resolución; no desplazarla silenciosamente.
4. Excluir fechas fuera de vigencia, bloqueos de la profesora y conflictos. La vista previa muestra excluidas y motivo. Confirmar por defecto todo-o-nada; nunca omitir clases sin informar.
5. Determinar los alumnos matriculados en cada fecha y tomar su tarifa vigente. Si falta una tarifa, hay un conflicto; no interpretar ausencia como clase gratis.
6. Crear sesión, participantes REGULAR y cargos correspondientes de forma atómica. Dos reglas semanales no significan siempre ocho clases: contar las fechas reales.
7. Guardar generation_batches con las reglas, membresías, tarifas y exclusiones confirmadas. Si se repite con la misma entrada, devolver las ocurrencias existentes sin sobrescribir cambios manuales ni duplicar participantes/cargos. Las participaciones canceladas no se recrean.
8. Si ya existe batch y cambiaron reglas/matrículas/tarifas para ese mes, devolver 409 GENERATION_INPUT_CHANGED con el impacto. No expandir las nuevas reglas sobre las anteriores: sus ids serían distintos y la unicidad por regla no evitaría duplicados. Para el MVP, ajustar las sesiones futuras explícitamente con reschedule/cancel/participants; la generación repetida no reconcilia calendarios modificados. Crear otra versión de horario puede usarse directamente para un mes todavía no generado.
9. Un cambio de horario afecta por defecto solo lo aún no generado. El endpoint de impacto enumera sesiones futuras existentes que requieren revisión. No se incluye un reconciliador masivo automático en el MVP. Los cambios de instancia ya aplicados se conservan al repetir la petición original del batch.

Las reglas recurrentes son una plantilla. Las sesiones concretas son la agenda real. Una recuperación se agenda explícitamente y no nace de expandir la plantilla semanal.

### 6.2 Cancelaciones individuales y grupales

La anticipación se calcula con hora del servidor y el inicio vigente de la sesión en el momento del aviso. Guardar el instante del aviso, umbral aplicado y clasificación resultante. No confiar en un timestamp arbitrario enviado por un alumno.

| Situación | Cobro original | Recuperación | Efecto sobre grupo |
| --- | --- | --- | --- |
| Alumno cancela con aviso temprano | Se conserva | Crear un derecho | Los demás siguen |
| Alumno cancela tarde o no se presenta | Se conserva | No crear | Los demás siguen |
| Profesora cancela toda la sesión | Se conserva, salvo ajuste manual | Un derecho por alumno elegible | Sesión cancelada |
| Emergencia aprobada como excepción | Se conserva | Puede concederse con motivo | Solo afectados |
| Solicitud de cambio pendiente | Sin cambios | No consumir ni crear todavía | Sin cambios |

Avisar y solicitar son acciones diferentes: cancelar comunica una decisión y clasifica el aviso inmediatamente; proponer un cambio crea una solicitud que no mueve ni cancela la sesión por sí sola. Una emergencia debe acompañar una cancelación cuando el alumno no asistirá. Si la excepción se aprueba después de una cancelación tardía, crear como máximo un derecho para esa participación.

Para una cancelación de la profesora, las participaciones previamente canceladas temprano ya tienen su derecho: reutilizarlo. Una cancelación tardía previa del alumno no se transforma automáticamente en recuperación por cancelar luego la profesora; mostrar el caso para resolución manual. Operaciones masivas son atómicas y devuelven el resultado por participante.

No permitir que un alumno cancele clases pasadas desde el portal. La profesora puede corregir registros con motivo y auditoría. Repetir una cancelación no genera nuevos derechos ni cargos. Mantener el historial del primer aviso que produjo efectos; las correcciones son eventos posteriores.

### 6.3 Recuperaciones

Un derecho corresponde a la duración original; el MVP exige recuperar la clase completa en una sesión de la misma duración. No fraccionar ni convertir minutos a dinero automáticamente. Puede asignarse a una sesión individual de recuperación o a una sesión grupal compatible con cupo y nivel, por decisión de la profesora. La matrícula original puede haber finalizado: el derecho ya pagado se conserva.

Flujo OPEN → RESERVED al asignarlo → FULFILLED cuando el alumno asiste. Si cancela temprano la recuperación, su participación se cancela y el mismo derecho vuelve a OPEN; no crear un derecho adicional. Si cancela tarde o no asiste, el derecho pasa a FORFEITED y no se cobra otra clase. Una cancelación de la profesora vuelve a abrir el derecho original. Una única participación activa por derecho evita usarlo dos veces.

Si el alumno ya tiene una participación REGULAR en la sesión destino, rechazar: una clase a la que ya tenía derecho por otro pago no puede consumir además una recuperación. La sesión destino debe pertenecer a la misma profesora. La selección de grupo o creación de una sesión individual no debe crear automáticamente una matrícula de pago.

### 6.4 Cambiar una sesión completa

Reagendar toda una sesión conserva su id, participaciones y cargos, y registra fechas anterior/nueva y motivo. Revalidar disponibilidad y conflictos para todos los participantes. No consume derechos porque sigue siendo la misma clase.

Para mover solo a un alumno de una sesión grupal, mantener la sesión original para los demás y utilizar la cancelación/recuperación individual o una excepción aprobada. No mover al grupo completo a partir de la solicitud de una persona.

Los enlaces del aula se resuelven desde la sesión o grupo y solo se devuelven a la profesora y participantes autorizados. Los cambios futuros del enlace general no deben exponerse a alumnos que no pertenecen al grupo.

### 6.5 Liquidación anticipada

1. Generar el calendario real del mes.
2. Crear o actualizar el borrador del alumno agregando sus cargos REGULAR del mes y comisión vigente, si corresponde. Las recuperaciones de pagos anteriores no se vuelven a cobrar.
3. La profesora revisa cantidades, precios, comisión, ajustes y vencimiento.
4. Emitir la liquidación; vencimiento normal el día 5 inclusive. Queda atrasada desde el día 6 si tiene deuda. La consulta no depende de un cron para cambiar un booleano.
5. Registrar una transferencia recibida y distribuirla entre liquidaciones del mismo alumno/moneda.
6. Cancelaciones con recuperación no cambian el importe anticipado. Los ajustes comerciales requieren acción explícita con motivo.

Una clase adicional después de emitir no debe pasar inadvertida. Su cargo queda pendiente de documentar: la profesora puede incorporarlo mediante un ajuste de débito vinculado al cargo, garantizando unicidad, o llevarlo a una liquidación complementaria en una extensión posterior. Para el MVP implementar el ajuste vinculado: `statement_adjustments.class_charge_id` NULL UNIQUE; mismo alumno, profesora, moneda y período; importe exactamente igual al cargo. Los reportes deben incluir cargos sin documentar.

Una liquidación DRAFT puede reconstruirse; una ISSUED solo recibe ajustes. Anular solo si no tiene pagos netos aplicados ni ajustes: conservarla VOID y sus líneas. En el MVP una liquidación anulada no se recrea automáticamente para el mismo mes; una emisión equivocada que deba seguir operando se corrige con ajustes. Esto evita romper la unicidad y perder historia.

## 7. Contrato REST

Base `/api/v1`. JSON camelCase. Fechas civiles `YYYY-MM-DD`, meses `YYYY-MM`, instantes ISO 8601 con offset explícito, zonas IANA. Importes y tasas como strings decimales para evitar pérdida de precisión en JavaScript. UUID como string.

Paginación uniforme: `page` desde 0, `size` máximo 100, `sort` con campos permitidos. Respuesta `{items,page,size,totalElements,totalPages}`. Exigir un rango acotado en agenda; máximo inicial 366 días. El filtro teacherId no amplía los permisos de TEACHER.

### 7.1 Autenticación y usuarios

| Método | Ruta | Función / acceso |
| --- | --- | --- |
| POST | `/auth/login` | Credenciales; devuelve access token y establece refresh cookie |
| GET | `/auth/csrf` | Obtener token CSRF para endpoints con cookie |
| POST | `/auth/refresh` | Rotar refresh; cookie + CSRF |
| POST | `/auth/logout` | Revocar sesión actual y borrar cookie; cookie + CSRF |
| POST | `/auth/logout-all` | Revocar todas las sesiones del usuario |
| POST | `/auth/forgot-password` | Respuesta genérica y envío local/controlado |
| POST | `/auth/reset-password` | Token de uso único; revocar sesiones |
| POST | `/auth/accept-invitation` | Establecer contraseña; no permite elegir rol |
| POST | `/auth/change-password` | Requiere contraseña actual; revoca sesiones |
| GET | `/me` | Cuenta, roles, permisos y perfiles vinculados |
| PATCH | `/me` | Nombre/zona; sin cambio de email o rol en este MVP |
| GET | `/users` | ADMIN; listado |
| GET | `/users/{id}` | ADMIN; detalle seguro |
| POST | `/users/invitations` | ADMIN para cualquier rol; TEACHER solo STUDENT de su alcance |
| POST | `/users/{id}/resend-invitation` | Mismo alcance de invitación; invalida token anterior |
| PUT | `/users/{id}/roles` | ADMIN; reemplazo validado y revocación de sesiones |
| PATCH | `/users/{id}/status` | ADMIN; activar/desactivar con protección del último admin |
| GET | `/roles` | ADMIN; catálogo |
| GET | `/permissions` | ADMIN; catálogo |

### 7.2 Enseñanza y calendario

| Método | Ruta | Función |
| --- | --- | --- |
| GET/POST | `/students` | Buscar/crear fichas; alcance profesora/admin |
| GET/PATCH | `/students/{id}` | Detalle o actualización de ficha; no permite cambiar userId directamente |
| POST | `/students/{id}/invite` | Vincular cuenta STUDENT mediante invitación |
| GET/POST | `/groups` | Listar/crear grupos o modalidad individual |
| GET/PATCH | `/groups/{id}` | Detalle/actualización, con control de capacidad |
| GET/POST | `/groups/{id}/enrollments` | Listar/matricular; rango de vigencia |
| PATCH | `/enrollments/{id}` | Cerrar/pausar; informar impacto sobre sesiones ya generadas |
| GET/POST | `/enrollments/{id}/rates` | Consultar/crear vigencias de tarifa |
| GET/POST | `/students/{id}/billing-settings` | Condiciones de comisión/método con vigencia |
| GET/POST | `/groups/{id}/schedule-versions` | Consultar/crear versión con reglas completas |
| GET | `/groups/{id}/schedule-impact?from=&to=` | Sesiones futuras existentes que requieren revisión al cambiar reglas |
| GET/POST | `/teacher-blocks` | Disponibilidad bloqueada; profesora/admin |
| DELETE | `/teacher-blocks/{id}` | Retirar bloqueo futuro con auditoría |
| POST | `/groups/{id}/generation-preview` | Vista previa sin persistir clases |
| POST | `/groups/{id}/generate` | Generación idempotente con período y preview version |
| GET | `/sessions?from=&to=&groupId=&studentId=` | Agenda filtrada por alcance |
| POST | `/sessions` | Clase manual; participantes explícitos |
| GET | `/sessions/{id}` | Detalle según DTO de rol |
| POST | `/sessions/{id}/participants/preview` | Impacto de añadir participantes regulares |
| POST | `/sessions/{id}/participants` | Agregar alumno; cupo, vigencia, tarifa y conflictos |
| POST | `/sessions/{id}/reschedule` | Mover sesión completa con motivo y versión |
| POST | `/sessions/{id}/cancel` | Cancelación de profesora para todos los participantes |
| POST | `/sessions/{id}/complete` | Registrar resultados por participante; no asumir que todos asistieron |
| POST | `/participations/{id}/cancel` | Cancelación individual; STUDENT solo propia |
| GET/POST | `/participations/{id}/change-requests` | Consultar/solicitar cambio o emergencia |
| POST | `/change-requests/{id}/resolve` | Profesora decide; operación atómica con efecto explícito |
| GET | `/makeup-entitlements?studentId=&status=` | Pendientes/historial según alcance |
| POST | `/makeup-entitlements/{id}/assign` | Asignar a sesión destino compatible |
| POST | `/makeup-entitlements/{id}/release` | Retirar una reserva con motivo sin perder el derecho |

`complete` exige resultados ATTENDED, NO_SHOW o CANCELLED ya documentado para todos los participantes activos. Solo se completa después de terminar la sesión. Las correcciones posteriores pasan por un caso de uso de rectificación con auditoría y versión; exponer `POST /sessions/{id}/correct-attendance` para profesora/admin. Si cambia el uso de un derecho, revalidar sus reservas antes de rectificar.

Las confirmaciones de vistas previas deben llevar un fingerprint o versiones de los datos consultados. Recalcular al confirmar y devolver 409 si cambió el horario, membresía, tarifa o disponibilidad. No tratar una vista previa como una reserva garantizada.

### 7.3 Cobros y portal

| Método | Ruta | Función |
| --- | --- | --- |
| POST | `/statements/preview` | Alumno/período/moneda; propuesta calculada |
| POST | `/statements/draft` | Crear/actualizar borrador idempotente |
| GET | `/statements?studentId=&period=&paymentStatus=` | Listar según alcance |
| GET | `/statements/{id}` | Líneas, ajustes, imputaciones, total y deuda |
| PATCH | `/statements/{id}/draft` | Vencimiento y ajustes justificados de borrador |
| POST | `/statements/{id}/issue` | Congelar y emitir |
| POST | `/statements/{id}/adjustments` | Corrección posterior con motivo; redistribuir pagos si hace falta |
| POST | `/statements/{id}/void` | Anulación restringida con motivo |
| GET/POST | `/payments` | Listar/registrar recepción de transferencia; profesora/admin |
| GET | `/payments/{id}` | Detalle e importe disponible |
| POST | `/payments/{id}/allocations` | Distribución atómica entre liquidaciones |
| POST | `/payment-allocations/{id}/reverse` | Revertir imputación con motivo |
| POST | `/payments/{id}/void` | Revertir imputaciones y anular pago |
| GET | `/students/{id}/account-summary?from=&to=` | Deudas por moneda, anticipos y recuperaciones separadas |
| GET | `/reports/monthly?period=` | Agenda, asistencia, cargos, recuperaciones, cobros, deuda |
| GET | `/reports/annual?year=` | Resumen por mes y moneda |
| GET | `/me/sessions?from=&to=` | Portal: clases propias y aula, sin datos ajenos |
| GET | `/me/statements` | Portal: liquidaciones propias |
| GET | `/me/payments` | Portal: pagos propios, sin detalles privados de terceros |
| GET | `/me/makeup-entitlements` | Portal: recuperaciones propias |
| GET | `/me/account-summary` | Portal: saldo, deuda y recuperaciones |

No se permite que el alumno registre como confirmado un pago. Carga de comprobantes para revisión es una extensión futura. No hay DELETE genérico de clases, alumnos, liquidaciones o pagos con historia.

### 7.4 Errores, concurrencia e idempotencia

Errores `application/problem+json`: type, title, status, detail seguro, instance, code estable, traceId y fieldErrors. Usar 400 para formato/validación, 401 sin autenticación, 403 para acción prohibida, 404 cuando el recurso no existe dentro del alcance del usuario, 409 para cupo, solapamiento, versión o transición inválida, 429 por límites. No devolver SQL, stacktrace, tokens ni detalles de otros alumnos.

Las mutaciones de recursos existentes requieren su `version` o If-Match con ETag; elegir un mecanismo uniforme y documentarlo. Las operaciones financieras, generación y asignación de recuperaciones aceptan `Idempotency-Key` con persistencia del resultado por usuario+ruta+clave y hash del cuerpo. Misma clave/cuerpo devuelve el mismo resultado; misma clave con otro cuerpo devuelve 409. Las restricciones naturales de unicidad siguen siendo obligatorias al vencer una clave. Para evitar transferencias duplicadas con claves distintas, ofrecer external_reference única por profesora/método cuando exista y advertencia de coincidencias cuando no.

Agregar `idempotency_records`: actor_id, route, key, request_hash, state, response_status, response_body seguro, expires_at, UNIQUE(actor_id,route,key). Reclamo de clave, cambio de negocio y registro de resultado deben ser transaccionales. No guardar tokens ni respuestas de login en esta tabla.

## 8. Autenticación y seguridad técnica

- Autenticación local para este MVP, sin implementar un servidor OAuth completo. JWT access token firmado mediante bibliotecas de Spring Security; no construir verificación criptográfica propia ni un filtro JWT artesanal.
- Access token de 10 minutos; claims mínimos sub, iss, aud, iat, nbf, exp, jti y securityVersion. Validar algoritmo permitido, firma, issuer, audience y tiempos. Claves RSA externas a Git; política de rotación documentada.
- Consultar estado activo, securityVersion y permisos vigentes de la cuenta en las peticiones autenticadas para que desactivación y cambio de roles sean efectivos inmediatamente. El tamaño inicial permite esa consulta; optimizar solo con evidencia.
- Contraseñas con PasswordEncoder robusto de Spring, por ejemplo BCrypt con costo medido; nunca texto plano ni cifrado reversible. Admitir passphrases y documentar el límite de bytes del encoder. No truncar contraseñas silenciosamente.
- Refresh token opaco aleatorio, 7 días configurables, con hash en PostgreSQL. Rotación atómica de un solo uso y detección de reutilización: revocar la familia. Probar dos refresh simultáneos. El frontend posterior serializará la renovación.
- Para el navegador: access token en memoria; refresh en cookie HttpOnly, Secure en producción, SameSite=Lax, Path=/api/v1/auth. Adoptar despliegue bajo el mismo sitio; si se cambia a sitios diferentes hay que revisar cookies y CSRF antes del frontend.
- CSRF y validación de Origin para refresh/logout y demás acciones que dependan de cookies. Cookie por sí sola no equivale a protección CSRF. Logout-all utiliza bearer y revoca todas las familias.
- HTTPS en producción, CORS con orígenes exactos configurados, sin wildcard con credenciales. Swagger y health con exposición mínima por ambiente; no exponer detalles del sistema ni endpoints de administración públicamente.
- Login, recuperación, invitación y refresh con rate limiting. Implementación local configurable para una instancia; documentar necesidad de almacenamiento compartido antes de escalar horizontalmente.
- Respuesta genérica a forgot-password; tokens de invitación y recuperación de uso único y TTL configurable. No enviar correos reales desde tests o perfil local. No imprimir tokens en logs: adaptador de correo de desarrollo a una bandeja local controlada.
- Crear administrador inicial mediante comando explícito y secreto de entorno; no password fijo ni seed automático de producción. Para esta instalación, el bootstrap crea también el perfil teachers y otorga ADMIN + TEACHER a la profesora, con zona IANA recibida como configuración, sin inferir su país del Excel. Seed de datos ficticios solo en dev/test y de forma opt-in.
- Registrar correlationId y métricas sin datos sensibles. Límites de tamaños, timeouts y paginación. Validar URLs de aula https sin visitar servidores arbitrarios desde el backend.
- Credenciales, claves y configuración en entorno; entregar `.env.example` sin secretos, `.gitignore`, configuración de producción y base con usuario de mínimos permisos apropiado al entorno. Ejecutar Flyway controladamente.

## 9. Reportes

El resumen mensual debe distinguir métricas que el Excel mezcla visualmente:

- Sesiones impartidas por profesora: una grupal cuenta una vez.
- Participaciones por alumno: una grupal con cinco alumnos tiene cinco participaciones.
- Clases REGULAR previstas/cobradas, asistidas, canceladas temprano, canceladas tarde y ausencias.
- Recuperaciones generadas, reservadas, realizadas y pendientes; minutos correspondientes.
- Total documentado por período de servicio, ajustes, pagos por fecha efectiva y deuda al consultar.
- Cargos todavía sin liquidación o ajuste vinculado.
- Dinero disponible sin imputar, separado de recuperaciones y separado por moneda.

Nunca sumar ingresos de monedas distintas. Nunca llamar ingresos cobrados al total de las liquidaciones. El anual puede mostrar columnas por mes como el Excel, pero debe provenir de los mismos datos del dominio, sin tablas duplicadas por mes o por año.

## 10. Ejemplos y aceptación funcional

Los ejemplos son sintéticos, aunque algunas cifras se inspiran en la tarifa visible del Excel.

1. Alumna A, individual, martes/jueves, 60 minutos, EUR 14.50/h y comisión mensual EUR 5.00. Un mes con ocho clases tiene cargos EUR 116.00 y total EUR 121.00. Una clase de 30 minutos cuesta EUR 7.25.
2. El calendario cambia desde el día 16 a una clase semanal. La generación usa ambas vigencias y cuenta ocurrencias reales; no multiplica semanas por dos. La agenda histórica se conserva.
3. Grupo con dos alumnos, una sesión de 60 minutos y tarifas EUR 12.00 y EUR 14.00: una sesión, dos participaciones y dos cargos distintos.
4. Un alumno de ese grupo cancela 30 horas antes: conserva el cargo y obtiene un derecho de 60 minutos; el compañero sigue con clase normal.
5. Cancela dos horas antes: conserva el cargo y no obtiene derecho. Reintentar la petición no duplica nada.
6. Recuperación del mes anterior realizada en el actual: aparece en la agenda y en el contador de recuperaciones, sin aumentar el total mensual.
7. Cancela temprano su recuperación: se reabre el mismo derecho. Cancela tarde: el derecho se pierde; no aparece otro cargo.
8. Profesora cancela la sesión grupal: cada participación elegible obtiene su derecho, sin crear duplicados sobre derechos existentes.
9. Paga EUR 70.00 sobre EUR 121.00: deuda EUR 51.00. Otro pago EUR 60.00 completa la deuda y deja EUR 9.00 disponibles para otro mes.
10. Una transferencia UYU se reconoce en EUR usando una tasa manual registrada; no se puede imputar UYU directamente a una liquidación EUR sin conversión.
11. Descuento posterior a un pago total: conserva líneas emitidas, agrega ajuste y deja el excedente recibido como disponible tras revertir/reaplicar imputaciones.
12. Dos solicitudes simultáneas para el último cupo: solo una se confirma. Dos imputaciones simultáneas no consumen el mismo dinero ni sobrepagan una deuda.
13. Un alumno cambia studentId, participationId, statementId o sessionId por el de otra persona: no obtiene datos ni puede modificar recursos ajenos. Tampoco recibe tarifas/nombres de compañeros en una clase compartida.
14. Generar el mes dos veces, incluso tras mover una sesión, no recrea la fecha original ni duplica cargos. La generación no reabre cancelaciones.
15. Cambiar la tarifa no modifica cargos previos. Añadir alumno a un grupo no lo agrega a sesiones pasadas.
16. Horas contiguas no se solapan. Una profesora no puede tener dos sesiones superpuestas; un alumno no puede participar en sesiones simultáneas de distintos grupos.
17. Cambios de horario de verano, fin de mes/año y umbral exacto de 24 horas están probados con Clock inyectable. El cobro del 1 al 5 es inclusivo y el atraso comienza el 6.
18. Desactivar usuario/cambiar roles/reestablecer contraseña invalida sesiones; refresh reutilizado revoca la familia. Un STUDENT no puede invitar usuarios, asignar roles ni confirmar pagos.
19. Alumno recién incorporado después del día 5: solo se generan clases desde su alta y la profesora define el vencimiento; no nace deuda atrasada por una fecha inventada.
20. Reagendar una sesión completa mueve a todos sus participantes sin crear cargos nuevos; cambiar solo un alumno no mueve a sus compañeros.

## 11. Plan de implementación para Cursor

Implementar por incrementos ejecutables. No desarrollar todo en un único cambio enorme ni dejar servicios vacíos como si estuvieran terminados. Cada fase debe tener migraciones, contrato y pruebas apropiadas antes de la siguiente. La autorización de este pedido cubre implementar localmente las fases; no requiere pedir permiso para cada archivo reversible.

1. **Base ejecutable:** Maven Wrapper, versiones fijadas, paquetes por módulo, perfiles, Docker Compose, PostgreSQL, Flyway, health, errores y OpenAPI. Prueba de migraciones desde cero.
2. **Identidad:** usuarios/roles/permisos, invitaciones, reset de contraseña, JWT, refresh rotativo, autorización por alcance y bootstrap seguro.
3. **Enseñanza y agenda:** profesora, alumnos, grupos, matrículas, tarifas, horarios versionados, generación con preview e idempotencia, cupos y solapamientos.
4. **Asistencia y recuperaciones:** cancelaciones individuales/grupales, solicitudes, excepciones, derechos y reservas sin doble consumo.
5. **Cobros:** cargos, borradores, emisión anticipada, comisión por alumno, ajustes, pagos parciales, asignaciones, anticipos y reversión.
6. **Portal y reportes:** endpoints propios, consultas mensuales/anuales, protección de datos compartidos y documentación operativa.

Entregables finales del backend:

- Código compilable y ejecutable, con Maven Wrapper y sin frontend.
- Migraciones Flyway versionadas; `ddl-auto=validate`, nunca `update` en producción.
- Dockerfile multistage y Compose de API + PostgreSQL, sin secretos reales.
- OpenAPI exportado y ejemplos HTTP utilizables, con credenciales ficticias y variables.
- Diagrama ER Mermaid en documentación y diccionario de datos coherente con las migraciones.
- README en español: requisitos, configuración, claves JWT de desarrollo, bootstrap, arranque, migraciones, pruebas, flujo de ejemplo y limitaciones.
- Pruebas unitarias de reglas y de integración con PostgreSQL/Testcontainers, incluyendo concurrencia, privacidad por objeto, generación, cancelaciones y saldos.
- CI mínima que compile, ejecute las pruebas y verifique migraciones; sin despliegue automático.
- Datos ficticios dev/test: una profesora, un alumno individual, dos de un grupo, tarifas diferentes, una recuperación y pagos parciales. Nunca datos del Excel adjunto.

No afirmar que una prueba pasó si no se ejecutó. Si faltan Java, Docker, acceso a dependencias o permisos del entorno, registrar el bloqueo exacto y los pasos de verificación pendientes. Nunca resolverlo eliminando tests relevantes, desactivando autorización o usando H2 como sustituto de las pruebas PostgreSQL.

## 12. Extensiones posteriores

Frontend React/TypeScript; importación/exportación Excel con conciliación; materiales y tareas; notificaciones; comprobantes; integración de calendario o videollamadas; paquetes o cuota fija; división de recuperaciones; devoluciones; créditos comerciales sin pago; facturación fiscal; más profesoras; SaaS multi-tenant.

La existencia de teacher_id facilita el alcance actual y una ampliación futura, pero esta versión no pretende ser un SaaS de academias. Incorporar varias organizaciones requerirá analizar aislamiento, administración, suscripciones y datos compartidos antes de habilitarlo.

## 13. Referencias técnicas oficiales

- Spring Boot, compatibilidad y requisitos: https://docs.spring.io/spring-boot/system-requirements.html
- Spring Security, JWT y validadores: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- PostgreSQL, rangos y exclusiones: https://www.postgresql.org/docs/17/rangetypes.html
- OAuth Security BCP, protección y rotación de refresh tokens como referencia de seguridad, sin afirmar que el login local implementa OAuth: https://www.rfc-editor.org/rfc/rfc9700.html
- IntelliJ IDEA, Spring Boot: https://www.jetbrains.com/help/idea/spring-boot.html
- Rider, alcance .NET: https://www.jetbrains.com/help/rider/Introduction.html

Las reglas de negocio provienen de la conversación y del Excel, no de estas referencias. Las versiones y dependencias se deben verificar nuevamente al crear el proyecto.
