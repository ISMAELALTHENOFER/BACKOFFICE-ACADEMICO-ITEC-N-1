"""Generates src/main/resources/data.sql: realistic seed data loaded by Spring Boot on startup.

Simulates the semesters 2025-1 .. 2026-2 in chronological order with the same rules the services apply
(prerequisites, 70 % attendance, average >= 6 regular, >= 8 promoted, final exams for REGULAR students),
so every stored status is consistent with the attendance and grades that produce it.

Usage (from BackOffice-WEB): python scripts/generate_data_sql.py
Seed users share the password below; the ADMIN user still comes from ADMIN_USERNAME / ADMIN_PASSWORD.
"""
import random
from datetime import date, datetime, time, timedelta
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

PASSWORD = "Itec2026"
# BCrypt(10) of PASSWORD, generated with Spring Security's BCrypt
PASSWORD_HASH = "$2a$10$962ATTHI5KI86vOujwBPH.ge0Hh4PNxBXBhaHblLlR96eb2pC2wl."
OUTPUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "data.sql"

rnd = random.Random(2026)

HOLIDAYS = {date.fromisoformat(d) for d in [
    "2025-03-24", "2025-04-02", "2025-04-17", "2025-04-18", "2025-05-01", "2025-05-02", "2025-06-16",
    "2025-06-20", "2025-07-09", "2025-08-15", "2025-10-12", "2025-11-21", "2025-11-24", "2025-12-08",
    "2026-03-24", "2026-04-02", "2026-04-03", "2026-05-01", "2026-05-25", "2026-06-15", "2026-07-09",
    "2026-07-10", "2026-08-17", "2026-10-12", "2026-11-23", "2026-12-07", "2026-12-08",
]}
DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"]
PASS, PROMOTION, MIN_ATTENDANCE = Decimal("6"), Decimal("8"), Decimal("70")
APPROVED = {"PASSED", "PROMOTED"}

# ---------------------------------------------------------------- rows per table
rows = {t: [] for t in [
    "time_slot", "career", "study_plan", "subject", "subject_prerequisite", "semester", "users", "user_roles",
    "teacher", "student", "student_career", "commission", "class_schedule", "class_schedule_time_slot",
    "enrollment", "exam", "grade", "attendance", "final_record", "audit_log"]}
COLUMNS = {
    "time_slot": "id, number, start_time, end_time",
    "career": "id, name",
    "study_plan": "id, career_id, name, start_date, end_date",
    "subject": "id, study_plan_id, code, name, year, semester, status",
    "subject_prerequisite": "subject_id, prerequisite_id",
    "semester": "id, year, number, start_date, end_date",
    "users": "id, username, password, name, last_name, dni, email, phone, active, created_at, updated_at",
    "user_roles": "user_id, role",
    "teacher": "id, user_id, status",
    "student": "id, user_id, status",
    "student_career": "id, student_id, career_id, study_plan_id, enrollment_year",
    "commission": "id, subject_id, semester_id, teacher_id, attendance_closed, attendance_closed_at",
    "class_schedule": "id, commission_id, day_of_week",
    "class_schedule_time_slot": "schedule_id, time_slot_id",
    "enrollment": "id, student_career_id, commission_id, status, final_grade, attendance_percentage, average, enrolled_at",
    "exam": "id, commission_id, type, date, description, makeup_of_id",
    "grade": "id, enrollment_id, exam_id, value, date",
    "attendance": "id, enrollment_id, schedule_id, date, status, reason, certificate, registered_by",
    "final_record": "id, exam_id, status, closed_at, closed_by",
    "audit_log": "id, action, entity, entity_id, old_value, new_value, reason, user_id, date",
}
ids = {t: 0 for t in rows}


def next_id(table):
    ids[table] += 1
    return ids[table]


def at(day, start_hour=8, end_hour=21):
    """A plausible moment on that day."""
    return datetime.combine(day, time(rnd.randint(start_hour, end_hour), rnd.randint(0, 59), rnd.randint(0, 59)))


def audit(action, entity, entity_id, old, new, reason, user_id, when):
    rows["audit_log"].append((next_id("audit_log"), action, entity, entity_id, old, new, reason, user_id, when))


# ---------------------------------------------------------------- catalog
SLOTS = [(1, "18:00", "18:40"), (2, "18:40", "19:20"), (3, "19:20", "20:00"),
         (4, "20:10", "20:50"), (5, "20:50", "21:30"), (6, "21:30", "22:10")]
for number, start, end in SLOTS:
    rows["time_slot"].append((next_id("time_slot"), number, start + ":00", end + ":00"))

CAREERS = {
    "PAS": ("Tecnicatura Superior en Programación y Análisis de Sistemas", "Plan 2023 - Res. 1840/22", "2023-03-01"),
    "RED": ("Tecnicatura Superior en Redes y Telecomunicaciones", "Plan 2024 - Res. 2215/23", "2024-03-01"),
}
career_id, plan_id = {}, {}
for key, (name, plan, start) in CAREERS.items():
    career_id[key] = next_id("career")
    rows["career"].append((career_id[key], name))
    plan_id[key] = next_id("study_plan")
    rows["study_plan"].append((plan_id[key], career_id[key], plan, start, None))
# The PAS career had an older plan, closed when Plan 2023 started
rows["study_plan"].append((next_id("study_plan"), career_id["PAS"], "Plan 2015 - Res. 0412/14", "2015-03-01", "2022-12-31"))

# code, name, year, semester, prerequisites, status, area (picks the teacher)
SUBJECTS = [
    ("PAS-101", "Programación I", 1, 1, [], "prog"),
    ("PAS-102", "Matemática I", 1, 1, [], "math"),
    ("PAS-103", "Sistemas Operativos", 1, 1, [], "infra"),
    ("PAS-104", "Inglés Técnico I", 1, 1, [], "eng"),
    ("PAS-105", "Arquitectura de Computadoras", 1, 1, [], "infra"),
    ("PAS-106", "Programación II", 1, 2, ["PAS-101"], "prog"),
    ("PAS-107", "Matemática II", 1, 2, ["PAS-102"], "math"),
    ("PAS-108", "Base de Datos I", 1, 2, ["PAS-101"], "db"),
    ("PAS-109", "Inglés Técnico II", 1, 2, ["PAS-104"], "eng"),
    ("PAS-110", "Análisis de Sistemas I", 1, 2, [], "sys"),
    ("PAS-201", "Programación III", 2, 1, ["PAS-106"], "prog"),
    ("PAS-202", "Base de Datos II", 2, 1, ["PAS-108"], "db"),
    ("PAS-203", "Estadística y Probabilidad", 2, 1, ["PAS-107"], "math"),
    ("PAS-204", "Análisis de Sistemas II", 2, 1, ["PAS-110"], "sys"),
    ("PAS-205", "Redes de Computadoras I", 2, 1, ["PAS-103"], "net"),
    ("PAS-206", "Programación Orientada a Objetos", 2, 2, ["PAS-201"], "prog"),
    ("PAS-207", "Ingeniería de Software I", 2, 2, ["PAS-204"], "sys"),
    ("PAS-208", "Redes de Computadoras II", 2, 2, ["PAS-205"], "net"),
    ("PAS-209", "Ética y Legislación Informática", 2, 2, [], "law"),
    ("PAS-210", "Taller de Programación COBOL", 2, 2, ["PAS-106"], "prog"),
    ("PAS-301", "Desarrollo Web", 3, 1, ["PAS-206", "PAS-202"], "prog"),
    ("PAS-302", "Ingeniería de Software II", 3, 1, ["PAS-207"], "sys"),
    ("PAS-303", "Seguridad Informática", 3, 1, ["PAS-208"], "net"),
    ("PAS-304", "Gestión de Proyectos", 3, 1, ["PAS-207"], "sys"),
    ("PAS-305", "Desarrollo de Aplicaciones Móviles", 3, 2, ["PAS-301"], "prog"),
    ("PAS-306", "Práctica Profesionalizante", 3, 2, ["PAS-301", "PAS-302"], "sys"),
    ("PAS-307", "Emprendedurismo e Innovación", 3, 2, [], "law"),
    ("RED-101", "Fundamentos de Redes", 1, 1, [], "net"),
    ("RED-102", "Matemática Aplicada", 1, 1, [], "math"),
    ("RED-103", "Electrónica Analógica", 1, 1, [], "elec"),
    ("RED-104", "Inglés Técnico", 1, 1, [], "eng"),
    ("RED-105", "Sistemas Operativos de Red", 1, 1, [], "infra"),
    ("RED-106", "Redes de Área Local", 1, 2, ["RED-101"], "net"),
    ("RED-107", "Cableado Estructurado", 1, 2, [], "net"),
    ("RED-108", "Electrónica Digital", 1, 2, ["RED-103"], "elec"),
    ("RED-109", "Administración de Servidores Linux", 1, 2, ["RED-105"], "infra"),
]
INACTIVE_SUBJECTS = {"PAS-210"}  # discontinued by the institute; no longer offered
subject = {}
for code, name, year, sem, prereqs, area in SUBJECTS:
    sid = next_id("subject")
    subject[code] = dict(id=sid, code=code, name=name, year=year, sem=sem, prereqs=prereqs, area=area,
                         plan=code[:3])
    rows["subject"].append((sid, plan_id[code[:3]], code, name, year, sem,
                            "INACTIVE" if code in INACTIVE_SUBJECTS else "ACTIVE"))
    for p in prereqs:
        rows["subject_prerequisite"].append((sid, subject[p]["id"]))

SEMESTERS = [(2025, 1, "2025-03-17", "2025-07-04"), (2025, 2, "2025-08-04", "2025-11-28"),
             (2026, 1, "2026-03-16", "2026-07-03"), (2026, 2, "2026-08-03", "2026-11-27"),
             (2027, 1, "2027-03-15", "2027-07-02")]
semester = {}
for y, n, s, e in SEMESTERS:
    semester[(y, n)] = dict(id=next_id("semester"), start=date.fromisoformat(s), end=date.fromisoformat(e))
    rows["semester"].append((semester[(y, n)]["id"], y, n, s, e))

# ---------------------------------------------------------------- people
FIRST_F = ["María", "Lucía", "Sofía", "Valentina", "Camila", "Martina", "Julieta", "Florencia", "Agustina", "Micaela",
           "Rocío", "Carolina", "Daniela", "Antonella", "Milagros", "Brenda", "Paula", "Natalia", "Abril", "Candela"]
FIRST_M = ["Juan", "Santiago", "Matías", "Lucas", "Nicolás", "Facundo", "Tomás", "Joaquín", "Franco", "Gonzalo",
           "Ezequiel", "Federico", "Agustín", "Bruno", "Lautaro", "Maximiliano", "Diego", "Marcos", "Ramiro", "Iván"]
LAST = ["González", "Rodríguez", "Gómez", "Fernández", "López", "Díaz", "Martínez", "Pérez", "Romero", "Sosa",
        "Álvarez", "Torres", "Ruiz", "Ramírez", "Flores", "Benítez", "Acosta", "Medina", "Herrera", "Suárez",
        "Aguirre", "Giménez", "Gutiérrez", "Pereyra", "Molina", "Castro", "Ortiz", "Silva", "Núñez", "Rojas",
        "Ledesma", "Vera", "Cabrera", "Ríos", "Ferreyra", "Godoy", "Morales", "Domínguez", "Quiroga", "Villalba"]
MAIL_DOMAINS = ["gmail.com", "gmail.com", "gmail.com", "hotmail.com", "outlook.com", "yahoo.com.ar"]
used_usernames, used_dnis, used_emails = set(), set(), set()


def plain(text):
    table = str.maketrans("áéíóúÁÉÍÓÚñÑü", "aeiouAEIOUnNu")
    return text.translate(table).lower().replace(" ", "")


def new_user(first, last, roles, dni_range, created, active=True, institutional=False):
    base = plain(first[0] + last)
    username, n = base, 1
    while username in used_usernames:
        n += 1
        username = f"{base}{n}"
    used_usernames.add(username)
    dni = str(rnd.randint(*dni_range))
    while dni in used_dnis:
        dni = str(rnd.randint(*dni_range))
    used_dnis.add(dni)
    domain = "itec1.edu.ar" if institutional else rnd.choice(MAIL_DOMAINS)
    local = f"{plain(first)}.{plain(last)}" if institutional else rnd.choice(
        [f"{plain(first)}.{plain(last)}", f"{plain(first)}{plain(last)}{rnd.randint(1, 99)}", f"{plain(first)[0]}{plain(last)}"])
    email = f"{local}@{domain}"
    while email in used_emails:
        email = f"{local}{rnd.randint(1, 999)}@{domain}"
    used_emails.add(email)
    phone = f"11-{rnd.choice('3456')}{rnd.randint(100, 999)}-{rnd.randint(1000, 9999)}" if rnd.random() < 0.9 else None
    uid = next_id("users")
    rows["users"].append((uid, username, PASSWORD_HASH, first, last, dni, email, phone, active, created, created))
    for role in roles:
        rows["user_roles"].append((uid, role))
    return dict(id=uid, username=username, name=f"{last}, {first}")


def person_name():
    first = rnd.choice(FIRST_F if rnd.random() < 0.5 else FIRST_M)
    return first, rnd.choice(LAST)


# Administrative staff (STAFF); one of them also coordinates the PAS career as a teacher
staff = [new_user("Graciela", "Benítez", ["STAFF"], (20000000, 26000000), at(date(2024, 11, 18)), institutional=True),
         new_user("Marcelo", "Pereyra", ["STAFF"], (25000000, 30000000), at(date(2024, 11, 18)), institutional=True)]

TEACHERS = [  # first, last, areas, status
    ("Alejandra", "Quiroga", ["prog", "sys"], "ACTIVE"),  # career coordinator: TEACHER + STAFF
    ("Hernán", "Castro", ["prog"], "ACTIVE"),
    ("Silvina", "Molina", ["math"], "ACTIVE"),
    ("Roberto", "Ledesma", ["infra", "elec"], "ACTIVE"),
    ("Verónica", "Ortiz", ["eng"], "ACTIVE"),
    ("Pablo", "Ferreyra", ["db"], "ACTIVE"),
    ("Claudia", "Villalba", ["sys", "law"], "ACTIVE"),
    ("Sergio", "Domínguez", ["net"], "ACTIVE"),
    ("Mariano", "Ríos", ["net", "infra"], "ACTIVE"),
    ("Liliana", "Cabrera", ["math"], "INACTIVE"),  # retired after 2025
    ("Gustavo", "Morales", ["elec"], "ACTIVE"),
]
teachers = []
for i, (first, last, areas, status) in enumerate(TEACHERS):
    roles = ["TEACHER", "STAFF"] if i == 0 else ["TEACHER"]
    user = new_user(first, last, roles, (17000000, 32000000), at(date(2025, 2, rnd.randint(10, 28))),
                    active=status == "ACTIVE", institutional=True)
    tid = next_id("teacher")
    rows["teacher"].append((tid, user["id"], status))
    teachers.append(dict(id=tid, user=user, areas=areas, active=status == "ACTIVE"))


def teacher_for(subj, year):
    # Stable assignment: a subject keeps its teacher; the retired teacher only taught in 2025
    pool = [t for t in teachers if subj["area"] in t["areas"] and (t["active"] or year == 2025)]
    return pool[sum(map(ord, subj["code"])) % len(pool)]


class Student:
    def __init__(self, career, cohort):
        first, last = person_name()
        self.created = at(date(cohort, 2, 1) + timedelta(days=rnd.randint(0, 40)))
        self.ability = rnd.choice([rnd.uniform(7.5, 9.2), rnd.uniform(5.8, 7.8), rnd.uniform(5.8, 7.8),
                                   rnd.uniform(4.2, 6.2)])
        self.presence = rnd.uniform(0.62, 0.97)
        self.career, self.cohort, self.first, self.last = career, cohort, first, last
        self.quits_after = None  # (year, number): last semester before leaving the institute
        self.history = {}  # subject code -> list of enrollment dicts
        self.sc = {}  # career -> student_career id
        self.start = {career: cohort}  # career -> enrollment year


students = []
for career, cohort, count in [("PAS", 2025, 16), ("PAS", 2026, 18), ("RED", 2026, 10)]:
    for _ in range(count):
        students.append(Student(career, cohort))
students[3].quits_after = (2025, 2)
students[11].quits_after = (2026, 1)
students[40].quits_after = (2026, 1)
for s in students:
    active = s.quits_after is None
    s.user = new_user(s.first, s.last, ["STUDENT"], (40000000, 47999999) if s.cohort == 2026 else (38000000, 46000000),
                      s.created, active=active)
    s.id = next_id("student")
    rows["student"].append((s.id, s.user["id"], "ACTIVE" if active else "INACTIVE"))
    s.sc[s.career] = next_id("student_career")
    rows["student_career"].append((s.sc[s.career], s.id, career_id[s.career], plan_id[s.career], s.cohort))
# Two PAS students from the 2025 cohort also started the networking career in 2026
for s in students[:16:7]:
    s.sc["RED"], s.start["RED"] = next_id("student_career"), 2026
    rows["student_career"].append((s.sc["RED"], s.id, career_id["RED"], plan_id["RED"], 2026))


def approved(s, code):
    return any(e["status"] in APPROVED for e in s.history.get(code, []))


def blocked(s, code):
    """IN_PROGRESS, REGULAR or approved courses block a new enrollment in the same subject."""
    return any(e["status"] in {"IN_PROGRESS", "REGULAR", "PROMOTED", "PASSED"} for e in s.history.get(code, []))


def grade_value(mean):
    value = max(1.0, min(10.0, rnd.gauss(mean, 1.3)))
    return Decimal(str(round(value * 2) / 2 if rnd.random() < 0.15 else round(value))).quantize(Decimal("0.1"))


def pct(num, den):
    return (Decimal(num * 100) / Decimal(den)).quantize(Decimal("0.01"), ROUND_HALF_UP)


REASONS = [("Certificado médico", "certificado_medico_{}.pdf"), ("Turno médico", "constancia_turno_{}.pdf"),
           ("Razones laborales", "constancia_laboral_{}.pdf"), ("Fallecimiento de familiar", None),
           ("Donación de sangre", "constancia_donacion_{}.jpg"), ("Paro de transporte", None)]

# ---------------------------------------------------------------- semesters
commissions = []
OPEN_IN_2026_2 = {"PAS-207", "PAS-109", "RED-109"}  # teachers have not closed attendance yet (today: 2026-12-06)


def run_semester(y, n):
    sem = semester[(y, n)]
    for career in ["PAS", "RED"]:
        offered = [c for c in subject.values() if c["plan"] == career and c["sem"] == n
                   and (c["code"] not in INACTIVE_SUBJECTS or y == 2025)]
        for code_index, subj in enumerate(sorted(offered, key=lambda c: (c["year"], c["code"]))):
            code = subj["code"]
            # Students take subjects up to their current year of the career, with prerequisites approved
            group = [s for s in students if career in s.sc and s.quits_after != "gone"
                     and y >= s.start[career] and subj["year"] <= y - s.start[career] + 1
                     and not blocked(s, code) and all(approved(s, p) for p in subj["prereqs"])]
            group = [s for s in group if rnd.random() < (0.97 if not s.history.get(code) else 0.8)]
            if not group:
                continue
            run_commission(y, n, subj, group, code_index)


def class_days(sem, day_index):
    d = sem["start"]
    while d.weekday() != day_index:
        d += timedelta(days=1)
    days = []
    while d <= sem["end"]:
        if d not in HOLIDAYS:
            days.append(d)
        d += timedelta(days=7)
    return days


def run_commission(y, n, subj, group, index):
    sem = semester[(y, n)]
    teacher = teacher_for(subj, y)
    cid = next_id("commission")
    closed = not (y == 2026 and n == 2 and subj["code"] in OPEN_IN_2026_2)
    closed_at = at(sem["end"] + timedelta(days=rnd.randint(1, 8)), 9, 22) if closed else None
    rows["commission"].append([cid, subj["id"], sem["id"], teacher["id"], closed, closed_at])
    commission = dict(id=cid, subj=subj, sem=sem, teacher=teacher, closed=closed, closed_at=closed_at, enrollments=[])
    commissions.append(commission)

    # Weekly schedule: first-year evening block 18:00-20:00, upper years 20:10-22:10; programming adds a second day
    day = (index + (subj["year"] - 1) * 2) % 5
    blocks = [(day, [1, 2, 3] if subj["year"] == 1 else [4, 5, 6])]
    if subj["area"] == "prog":
        blocks.append(((day + 2) % 5, [4, 5, 6] if subj["year"] == 1 else [1, 2, 3]))
    sessions = []  # (date, schedule_id)
    for day_index, slots in blocks:
        sch = next_id("class_schedule")
        rows["class_schedule"].append((sch, cid, DAYS[day_index]))
        for slot in slots:
            rows["class_schedule_time_slot"].append((sch, slot))
        sessions += [(d, sch) for d in class_days(sem, day_index)]
    sessions.sort()

    # Exams on class days: optional practical work, two midterms and the makeups the failures require
    def on_class(fraction):
        return sessions[min(len(sessions) - 1, int(len(sessions) * fraction))][0]
    exams = []
    if rnd.random() < 0.6:
        exams.append(("PRACTICAL_ASSIGNMENT", on_class(0.35), "Trabajo práctico integrador", None))
    exams.append(("MIDTERM", on_class(0.5), "Primer parcial", None))
    exams.append(("MIDTERM", on_class(0.85), "Segundo parcial", None))

    enrollments = []
    for s in group:
        eid = next_id("enrollment")
        dropped_week = None
        if s.quits_after == (y, n) or rnd.random() < 0.04:
            dropped_week = rnd.randint(3, len(sessions) // 2)
        e = dict(id=eid, s=s, status="IN_PROGRESS", grades=[], present=0, final=None, dropped=dropped_week,
                 formal_drop=dropped_week is not None and rnd.random() < 0.35, commission=commission,
                 enrolled=at(sem["start"] - timedelta(days=rnd.randint(4, 25)), 9, 19))
        s.history.setdefault(subj["code"], []).append(e)
        enrollments.append(e)
    commission["enrollments"] = enrollments

    # Attendance, registered by the teacher the same night or within two days
    for k, (d, sch) in enumerate(sessions):
        if d > date(2026, 12, 6):
            break
        for e in enrollments:
            if e["dropped"] is not None and k >= e["dropped"]:
                continue
            present = rnd.random() < e["s"].presence
            status, reason, cert = "PRESENT", None, None
            aid = next_id("attendance")
            when = at(d + timedelta(days=rnd.choice([0, 0, 0, 1, 2])), 19, 23)
            audit("ATTENDANCE_ENTRY", "attendance", aid, None, "PRESENT" if present else "ABSENT", None,
                  teacher["user"]["id"], when)
            if present:
                e["present"] += 1
            elif rnd.random() < 0.18:
                status, (reason, cert) = "JUSTIFIED", rnd.choice(REASONS)
                cert = cert.format(d.isoformat()) if cert else None
                e["present"] += 1
                who = rnd.choice(staff + [teacher["user"]])["id"]
                audit("ATTENDANCE_JUSTIFICATION", "attendance", aid, "ABSENT", "JUSTIFIED", reason, who,
                      at(d + timedelta(days=rnd.randint(1, 6)), 8, 18))
            else:
                status = "ABSENT"
            rows["attendance"].append((aid, e["id"], sch, d, status, reason, cert, teacher["user"]["id"]))
    held = len([1 for d, _ in sessions if d <= date(2026, 12, 6)])

    # Grades, loaded a few days after each exam
    exam_ids = {}
    for etype, d, desc, _ in exams:
        xid = next_id("exam")
        exam_ids[desc] = xid
        rows["exam"].append((xid, cid, etype, d, desc, None))
        for e in enrollments:
            if e["dropped"] is not None and sessions[e["dropped"]][0] <= d:
                continue
            value = grade_value(e["s"].ability)
            e["grades"].append(dict(exam=desc, value=value))
            gid = next_id("grade")
            rows["grade"].append((gid, e["id"], xid, value, at(d + timedelta(days=rnd.randint(2, 9)), 9, 22)))
            e.setdefault("grade_ids", []).append((gid, value, teacher))
    # Makeups: one per midterm, a week before the end, for students who failed it; one open commission lacks it
    makeup_day = sessions[-1][0]
    skip_makeup = y == 2026 and n == 2 and subj["code"] == "PAS-207"
    for midterm in ["Primer parcial", "Segundo parcial"]:
        failed = [e for e in enrollments if any(g["exam"] == midterm and g["value"] < PASS for g in e["grades"])]
        if not failed or skip_makeup:
            continue
        xid = next_id("exam")
        rows["exam"].append((xid, cid, "MAKEUP", makeup_day, "Recuperatorio " + midterm.lower(), exam_ids[midterm]))
        for e in failed:
            value = grade_value(e["s"].ability + 0.8)
            for g in e["grades"]:
                if g["exam"] == midterm:
                    g["exam"] += " (recuperado)"
            e["grades"].append(dict(exam="makeup", value=value))
            rows["grade"].append((next_id("grade"), e["id"], xid, value,
                                  at(makeup_day + timedelta(days=rnd.randint(1, 4)), 9, 22)))

    # A few grade corrections, as the teacher would record them
    for e in enrollments:
        if e.get("grade_ids") and rnd.random() < 0.03:
            gid, value, t = e["grade_ids"][0]
            audit("GRADE_UPDATE", "grade", gid, str(value - 1 if value > 1 else value + 1), str(value), None,
                  t["user"]["id"], at(sem["end"] - timedelta(days=rnd.randint(10, 40)), 9, 22))

    # Stored values, as AttendanceService and GradeService keep them
    for e in enrollments:
        effective = [g["value"] for g in e["grades"] if "(recuperado)" not in g["exam"]]
        e["average"] = (sum(effective) / len(effective)).quantize(Decimal("0.01"), ROUND_HALF_UP) if effective else None
        e["percentage"] = pct(e["present"], held) if held else None
        if e["formal_drop"]:
            e["status"] = "DROPPED"
        elif closed:
            if e["average"] is None or e["percentage"] < MIN_ATTENDANCE or e["average"] < PASS:
                e["status"] = "RETAKE"
            else:
                e["status"] = "PROMOTED" if e["average"] >= PROMOTION else "REGULAR"
    if closed:
        audit("ATTENDANCE_CLOSE", "commission", cid, "OPEN", "CLOSED", None, teacher["user"]["id"], closed_at)


# One correction: attendance of a 2026-1 commission reopened by staff and closed again by the teacher
def reopen_example():
    c = next(c for c in commissions if c["sem"] is semester[(2026, 1)] and c["closed"])
    when = c["closed_at"] + timedelta(days=2)
    audit("ATTENDANCE_REOPEN", "commission", c["id"], "CLOSED", "OPEN",
          "Se justificó una inasistencia presentada fuera de término", staff[0]["id"], when)
    audit("ATTENDANCE_CLOSE", "commission", c["id"], "OPEN", "CLOSED", None, c["teacher"]["user"]["id"],
          when + timedelta(hours=3))
    c["closed_at"] = when + timedelta(hours=3)
    row = next(r for r in rows["commission"] if r[0] == c["id"])
    row[5] = c["closed_at"]


# ---------------------------------------------------------------- final exams
FINAL_CALLS = [date(2025, 7, 23), date(2025, 12, 10), date(2026, 2, 25), date(2026, 7, 22), date(2026, 12, 14)]


def run_final_call(call):
    graded_call = call < date(2026, 12, 6)
    for c in commissions:
        if not c["closed"] or c["closed_at"].date() >= call:
            continue
        eligible = [e for e in c["enrollments"] if e["status"] == "REGULAR"
                    and all(approved(e["s"], p) for p in c["subj"]["prereqs"])]
        if not eligible:
            continue
        xid = next_id("exam")
        rows["exam"].append((xid, c["id"], "FINAL", call, f"Mesa de examen {call.strftime('%m/%Y')}", None))
        rid = next_id("final_record")
        teacher_user = c["teacher"]["user"]["id"]
        if not graded_call:
            rows["final_record"].append((rid, xid, "OPEN", None, None))
            continue
        # Closing requires a grade for every eligible REGULAR student (RN-24)
        for e in eligible:
            value = grade_value(e["s"].ability + 0.5)
            rows["grade"].append((next_id("grade"), e["id"], xid, value, at(call, 18, 22)))
            e["final"] = value
            e["status"] = "PASSED" if value >= PASS else "FAILED"
        closed_at = at(call + timedelta(days=rnd.randint(0, 3)), 18, 23)
        rows["final_record"].append((rid, xid, "CLOSED", closed_at, teacher_user))
        audit("FINAL_RECORD_CLOSE", "final_record", rid, "OPEN", "CLOSED", None, teacher_user, closed_at)


# ---------------------------------------------------------------- timeline
run_semester(2025, 1)
run_final_call(FINAL_CALLS[0])
for s in students:
    if s.quits_after == (2025, 1):
        s.quits_after = "gone"
run_semester(2025, 2)
for s in students:
    if s.quits_after == (2025, 2):
        s.quits_after = "gone"
run_final_call(FINAL_CALLS[1])
run_final_call(FINAL_CALLS[2])
run_semester(2026, 1)
reopen_example()
for s in students:
    if s.quits_after == (2026, 1):
        s.quits_after = "gone"
run_final_call(FINAL_CALLS[3])
run_semester(2026, 2)
run_final_call(FINAL_CALLS[4])

for c in commissions:
    for e in c["enrollments"]:
        rows["enrollment"].append((e["id"], e["s"].sc[c["subj"]["plan"]], c["id"], e["status"], e["final"],
                                   e["percentage"], e["average"], e["enrolled"]))
rows["audit_log"].sort(key=lambda r: r[8])
rows["audit_log"] = [(i + 1, *r[1:]) for i, r in enumerate(rows["audit_log"])]


# ---------------------------------------------------------------- output
def sql(value):
    if value is None:
        return "NULL"
    if isinstance(value, bool):
        return "TRUE" if value else "FALSE"
    if isinstance(value, (int, Decimal)):
        return str(value)
    if isinstance(value, datetime):
        return f"'{value:%Y-%m-%d %H:%M:%S}'"
    return "'" + str(value).replace("'", "''") + "'"


ORDER = ["time_slot", "career", "study_plan", "subject", "subject_prerequisite", "semester", "users", "user_roles",
         "teacher", "student", "student_career", "commission", "class_schedule", "class_schedule_time_slot",
         "enrollment", "exam", "grade", "attendance", "final_record", "audit_log"]
out = [
    "-- Seed data for development and demos. GENERATED by scripts/generate_data_sql.py: edit the script, not this file.",
    "-- Loaded on every startup after Hibernate recreates the schema (spring.jpa.hibernate.ddl-auto=create).",
    f"-- Every seed user logs in with the password: {PASSWORD}",
    "",
]
for table in ORDER:
    data = rows[table]
    if table == "exam":  # makeups reference their midterm, so insert in id order
        data = sorted(data)
    for i in range(0, len(data), 400):
        chunk = data[i:i + 400]
        values = ",\n".join("(" + ", ".join(sql(v) for v in r) + ")" for r in chunk)
        out.append(f"INSERT INTO {table} ({COLUMNS[table]}) VALUES\n{values};\n")
OUTPUT.write_text("\n".join(out), encoding="utf-8")
print(f"{OUTPUT.name}: " + ", ".join(f"{t}={len(rows[t])}" for t in ORDER))
