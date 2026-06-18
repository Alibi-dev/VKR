import base64
import io
import os
import shutil
import uuid
from datetime import date
from typing import List

from PIL import Image
from fastapi import FastAPI, Depends, HTTPException, status, File, UploadFile
from fastapi.staticfiles import StaticFiles
from sqlalchemy.orm import Session

from auth import (
    get_password_hash, create_access_token, create_db_refresh_token,
    authenticate_user, verify_refresh_token, revoke_refresh_token,
    get_current_user, get_db
)
from db.database import engine
from db.models import Base, User, MedicalImage, RefreshToken, Doctor, AppointmentSlot
from schemas import BloodTestRequest, BloodTestResponse
from schemas import DoctorCreate, DoctorResponse, SlotCreate, AppointmentSlotResponse, BookingRequest
from schemas import MedicalTestRequest, MedicalTestResponse, TestParameterResult
from schemas import UserCreate, UserLogin, TokenPair, TokenRefreshRequest, MedicalImageResponse, UserResponse
from schemas import UserUpdate

import time

Base.metadata.create_all(bind=engine)
UPLOAD_DIR = "media"
os.makedirs(UPLOAD_DIR, exist_ok=True)
app = FastAPI()


@app.post('/register', response_model=TokenPair)
def register(user: UserCreate, db: Session = Depends(get_db)):
    db_user = db.query(User).filter(User.username == user.username).first()
    if db_user:
        raise HTTPException(status_code=409, detail=f"Username '{user.username}' is already registered!")
    db_email = db.query(User).filter(User.email == user.email).first()
    if db_email:
        raise HTTPException(status_code=409, detail=f"Email '{user.email}' is already registered!")
    hashed_password = get_password_hash(user.password) # Hash the user's password
    new_user = User(username=user.username, email=user.email, hashed_password=hashed_password)
    db.add(new_user)
    db.commit()
    db.refresh(new_user)
    access_token = create_access_token({"sub": new_user.username})
    refresh_token = create_db_refresh_token(new_user, db)
    return {"access_token": access_token, "refresh_token": refresh_token, "token_type": "bearer"}

@app.post('/login', response_model=TokenPair)
def login(user: UserLogin, db: Session = Depends(get_db)):
    db_user = authenticate_user(db, user.username, user.password)
    if not db_user:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Incorrect username or password!")
    access_token = create_access_token({"sub": db_user.username})
    refresh_token = create_db_refresh_token(db_user, db)
    return {"access_token": access_token, "refresh_token": refresh_token, "token_type": "bearer"}

@app.post('/refresh', response_model=TokenPair)
def refresh_tokens(request: TokenRefreshRequest, db: Session = Depends(get_db)):
    db_token = verify_refresh_token(db, request.refresh_token)
    if not db_token:
        raise HTTPException(status_code=401, detail="Invalid or expired refresh token!")
    user = db_token.user
    revoke_refresh_token(db, db_token)
    access_token = create_access_token({"sub": user.username})
    refresh_token = create_db_refresh_token(user, db)
    return {"access_token": access_token, "refresh_token": refresh_token, "token_type": "bearer"}


@app.get("/privilege")
def privileged_value(current_user: User = Depends(get_current_user)):
    print(current_user.username + " accessed privileged route!")
    return {"privilege": 777}

@app.get("/me", response_model=UserResponse)
def get_me(current_user: User = Depends(get_current_user)):
    return current_user


@app.delete("/me", status_code=status.HTTP_200_OK)
def delete_account(
        current_user: User = Depends(get_current_user),
        db: Session = Depends(get_db)
):

    user_images = db.query(MedicalImage).filter(MedicalImage.user_id == current_user.id).all()

    for img in user_images:
        if img.filename and os.path.exists(img.filename):
            try:
                os.remove(img.filename)
            except OSError as e:
                print(f"Error deleting file {img.filename}: {e}")

    db.query(MedicalImage).filter(MedicalImage.user_id == current_user.id).delete()
    db.query(RefreshToken).filter(RefreshToken.user_id == current_user.id).delete()

    user_to_delete = db.query(User).filter(User.id == current_user.id).first()

    if user_to_delete:
        db.delete(user_to_delete)
        db.commit()

    return {"detail": f"User {current_user.username} and all associated data have been deleted."}


@app.put("/me", response_model=UserResponse)
def update_profile(
        user_update: UserUpdate,
        current_user: User = Depends(get_current_user),
        db: Session = Depends(get_db)
):
    if user_update.gender is not None:
        current_user.gender = user_update.gender
    if user_update.birth_date is not None:
        current_user.birth_date = user_update.birth_date

    db.commit()
    db.refresh(current_user)
    return current_user


app.mount("/media", StaticFiles(directory="media"), name="media")

@app.post("/avatar", response_model=UserResponse)
async def upload_avatar(
        file: UploadFile = File(...),
        current_user: User = Depends(get_current_user),
        db: Session = Depends(get_db)
):
    file_extension = os.path.splitext(file.filename)[1] or ".jpg"
    filename = f"avatar_{current_user.id}_{uuid.uuid4().hex[:8]}{file_extension}"
    file_path = os.path.join(UPLOAD_DIR, filename)

    with open(file_path, "wb") as buffer:
        shutil.copyfileobj(file.file, buffer)

    if current_user.avatar and os.path.exists(current_user.avatar):
        os.remove(current_user.avatar)

    current_user.avatar = file_path
    db.commit()
    db.refresh(current_user)
    return current_user


@app.delete("/avatar", response_model=UserResponse)
def delete_avatar(
        current_user: User = Depends(get_current_user),
        db: Session = Depends(get_db)
):
    if current_user.avatar and os.path.exists(current_user.avatar):
        os.remove(current_user.avatar)

    current_user.avatar = None
    db.commit()
    db.refresh(current_user)
    return current_user

@app.post("/doctors", response_model=DoctorResponse)
def create_doctor(doctor: DoctorCreate, db: Session = Depends(get_db)):
    new_doctor = Doctor(full_name=doctor.full_name, specialization=doctor.specialization)
    db.add(new_doctor)
    db.commit()
    db.refresh(new_doctor)
    return new_doctor

@app.get("/doctors", response_model=List[DoctorResponse])
def get_all_doctors(db: Session = Depends(get_db)):
    doctors = db.query(Doctor).all()
    return doctors


@app.post("/slots", response_model=AppointmentSlotResponse)
def create_slot(slot: SlotCreate, db: Session = Depends(get_db)):
    # Проверяем, существует ли врач
    doctor = db.query(Doctor).filter(Doctor.id == slot.doctor_id).first()
    if not doctor:
        raise HTTPException(status_code=404, detail="Doctor not found")

    new_slot = AppointmentSlot(
        doctor_id=slot.doctor_id,
        slot_date=slot.slot_date,
        slot_time=slot.slot_time,
        is_available=True
    )
    db.add(new_slot)
    db.commit()
    db.refresh(new_slot)
    return new_slot


@app.get("/slots", response_model=List[AppointmentSlotResponse])
def get_slots_by_doctor_and_date(
        doctor_id: int,
        date: date,
        db: Session = Depends(get_db)
):
    slots = db.query(AppointmentSlot).filter(
        AppointmentSlot.doctor_id == doctor_id,
        AppointmentSlot.slot_date == date
    ).order_by(AppointmentSlot.slot_time).all()

    return slots


@app.post("/book", response_model=AppointmentSlotResponse)
def book_slot(
        booking: BookingRequest,
        current_user: User = Depends(get_current_user),
        db: Session = Depends(get_db)
):
    slot = db.query(AppointmentSlot).filter(AppointmentSlot.id == booking.slot_id).with_for_update().first()

    if not slot:
        raise HTTPException(status_code=404, detail="Слот не найден")

    if not slot.is_available:
        raise HTTPException(status_code=409, detail="Извините, этот слот уже занят")

    slot.is_available = False
    slot.user_id = current_user.id

    db.commit()
    db.refresh(slot)

    return slot


@app.get("/my-appointments", response_model=List[AppointmentSlotResponse])
def get_my_appointments(
        current_user: User = Depends(get_current_user),
        db: Session = Depends(get_db)
):
    my_slots = db.query(AppointmentSlot).filter(AppointmentSlot.user_id == current_user.id).all()

    response = []
    for s in my_slots:
        response.append(AppointmentSlotResponse(
            id=s.id,
            doctor_id=s.doctor_id,
            slot_date=s.slot_date,
            slot_time=s.slot_time,
            is_available=s.is_available,
            doctor_name=s.doctor.full_name
        ))
    return response


@app.post("/analyze-blood", response_model=BloodTestResponse)
def analyze_blood(
        request: BloodTestRequest,
        current_user: User = Depends(get_current_user)
):
    deviations = []

    # Простые референсные значения (нормы)
    if not (120.0 <= request.hemoglobin <= 160.0):
        deviations.append("Гемоглобин")
    if not (3.8 <= request.erythrocytes <= 5.5):
        deviations.append("Эритроциты")
    if not (4.0 <= request.leukocytes <= 9.0):
        deviations.append("Лейкоциты")
    if not (150.0 <= request.platelets <= 400.0):
        deviations.append("Тромбоциты")

    if deviations:
        message = f"Выявлены отклонения в показателях: {', '.join(deviations)}. Рекомендуется консультация терапевта."
        return BloodTestResponse(status="deviation", message=message, needs_doctor=True)
    else:
        return BloodTestResponse(status="ok", message="Все показатели в пределах нормы. Вы здоровы!",
                                 needs_doctor=False)


EXPERT_KNOWLEDGE_BASE = {
    "cbc": {
        "hemoglobin": {
            "name": "Гемоглобин",
            "specialist": "Гематолог",
            "male": lambda age: {"min": 120, "max": 160, "crit_min": 90, "crit_max": 200} if age >= 65 else {
                "min": 130, "max": 160, "crit_min": 90, "crit_max": 200},
            "female": lambda age: {"min": 120, "max": 140, "crit_min": 80, "crit_max": 180} if age >= 15 else {
                "min": 110, "max": 140, "crit_min": 70, "crit_max": 170},
            "low_msg": "Анемия (возможен дефицит железа, кровопотеря)",
            "high_msg": "Эритроцитоз (сгущение крови, обезвоживание)"
        },
        "leukocytes": {
            "name": "Лейкоциты",
            "specialist": "Терапевт",
            "male": lambda age: {"min": 4.0, "max": 9.0, "crit_min": 2.0, "crit_max": 15.0} if age >= 15 else {
                "min": 5.0, "max": 14.5, "crit_min": 3.0, "crit_max": 25.0},
            "female": lambda age: {"min": 4.0, "max": 9.0, "crit_min": 2.0, "crit_max": 15.0} if age >= 15 else {
                "min": 5.0, "max": 14.5, "crit_min": 3.0, "crit_max": 25.0},
            "low_msg": "Лейкопения (ослабление иммунитета, вирусная инфекция)",
            "high_msg": "Лейкоцитоз (воспалительный или бактериальный процесс)"
        }
    },
    "lipid": {
        "cholesterol": {
            "name": "Общий холестерин",
            "specialist": "Кардиолог",
            "male": lambda age: {"min": 3.2, "max": 6.2, "crit_min": 2.0, "crit_max": 7.8} if age >= 50 else {
                "min": 3.2, "max": 5.2, "crit_min": 2.0, "crit_max": 7.8},
            "female": lambda age: {"min": 3.2, "max": 6.5, "crit_min": 2.0, "crit_max": 8.0} if age >= 50 else {
                "min": 3.2, "max": 5.2, "crit_min": 2.0, "crit_max": 7.8},
            "low_msg": "Гипохолестеринемия (истощение, гипертиреоз)",
            "high_msg": "Гиперхолестеринемия (риск атеросклероза)"
        },
        "ldl": {
            "name": "ЛПНП («плохой»)",
            "specialist": "Кардиолог",
            "male": lambda age: {"min": 1.7, "max": 3.5, "crit_min": 1.0, "crit_max": 4.9},
            "female": lambda age: {"min": 1.7, "max": 3.5, "crit_min": 1.0, "crit_max": 4.9},
            "low_msg": "Низкий уровень ЛПНП (вариант нормы или истощение)",
            "high_msg": "Высокий риск образования атеросклеротических бляшек"
        },
        "hdl": {
            "name": "ЛПВП («хороший»)",
            "specialist": "Кардиолог",
            "male": lambda age: {"min": 1.0, "max": 2.1, "crit_min": 0.5, "crit_max": 3.0},
            "female": lambda age: {"min": 1.2, "max": 2.2, "crit_min": 0.7, "crit_max": 3.0},
            "low_msg": "Дефицит ЛПВП (повышенный риск ишемической болезни сердца)",
            "high_msg": "Хороший антиатерогенный эффект (норма)"
        },
        "triglycerides": {
            "name": "Триглицериды",
            "specialist": "Кардиолог",
            "male": lambda age: {"min": 0.5, "max": 1.7, "crit_min": 0.3, "crit_max": 4.5},
            "female": lambda age: {"min": 0.5, "max": 1.7, "crit_min": 0.3, "crit_max": 4.5},
            "low_msg": "Снижение (недостаток питания, гипертиреоз)",
            "high_msg": "Гипертриглицеридемия (риск панкреатита и диабета)"
        }
    },
    "biochem": {
        "total_protein": {
            "name": "Общий белок",
            "specialist": "Терапевт",
            "male": lambda age: {"min": 60, "max": 80, "crit_min": 45, "crit_max": 90} if age >= 65 else {
                "min": 64, "max": 83, "crit_min": 50, "crit_max": 95},
            "female": lambda age: {"min": 60, "max": 80, "crit_min": 45, "crit_max": 90} if age >= 65 else {"min": 64, "max": 83, "crit_min": 50, "crit_max": 95},
            "low_msg": "Гипопротеинемия (голодание, болезни печени/почек)",
            "high_msg": "Гиперпротеинемия (обезвоживание, инфекции)"
        },
        "alt": {
            "name": "АЛТ",
            "specialist": "Гастроэнтеролог",
            "male": lambda age: {"min": 0, "max": 41, "crit_min": 0, "crit_max": 150},
            "female": lambda age: {"min": 0, "max": 33, "crit_min": 0, "crit_max": 150},
            "low_msg": "Норма",
            "high_msg": "Повреждение клеток печени (гепатит, токсикоз)"
        },
        "ast": {
            "name": "АСТ",
            "specialist": "Гастроэнтеролог",
            "male": lambda age: {"min": 0, "max": 40, "crit_min": 0, "crit_max": 150},
            "female": lambda age: {"min": 0, "max": 32, "crit_min": 0, "crit_max": 150},
            "low_msg": "Норма",
            "high_msg": "Повреждение печени или сердечной мышцы (миокарда)"
        }
    }
}

@app.post("/analyze-test", response_model=MedicalTestResponse)
def analyze_medical_test(
        request: MedicalTestRequest,
        current_user: User = Depends(get_current_user)
):
    start_time = time.perf_counter()

    detailed_results = []
    has_critical = False
    has_warning = False

    # Заменяем set() на переменную для хранения одного (первого) специалиста
    primary_specialist = None

    test_norms = EXPERT_KNOWLEDGE_BASE.get(request.test_type, {})

    for param_id, user_value in request.parameters.items():
        if param_id in test_norms:
            rules = test_norms[param_id]
            gender_lambda = rules.get(request.gender)
            if not gender_lambda:
                continue

            gender_rules = gender_lambda(request.age)
            param_name = rules["name"]
            norm_range_str = f"{gender_rules['min']} - {gender_rules['max']}"

            status = "normal"
            interpretation = "Показатель в пределах нормы"

            if user_value <= gender_rules["crit_min"]:
                status = "critical"
                interpretation = f"КРИТИЧЕСКОЕ СНИЖЕНИЕ. {rules['low_msg']}"
            elif user_value < gender_rules["min"]:
                status = "warning"
                interpretation = f"Умеренное снижение. {rules['low_msg']}"
            elif user_value >= gender_rules["crit_max"]:
                status = "critical"
                interpretation = f"КРИТИЧЕСКОЕ ПОВЫШЕНИЕ. {rules['high_msg']}"
            elif user_value > gender_rules["max"]:
                status = "warning"
                interpretation = f"Умеренное повышение. {rules['high_msg']}"

            # Если найдено отклонение и специалист еще не назначен, назначаем его
            if status != "normal":
                if status == "critical": has_critical = True
                if status == "warning": has_warning = True

                if primary_specialist is None:
                    primary_specialist = rules.get("specialist", "Терапевт")

            detailed_results.append(TestParameterResult(
                parameter_name=param_name,
                user_value=user_value,
                normal_range=norm_range_str,
                status=status,
                interpretation=interpretation
            ))

    # Вычисление Коэффициента Атерогенности (КА)
    if request.test_type == "lipid":
        chol = request.parameters.get("cholesterol")
        hdl = request.parameters.get("hdl")
        if chol and hdl and hdl > 0:
            ater_coef = round((chol - hdl) / hdl, 2)
            ka_max = 3.5 if request.gender == "male" else 3.0

            ka_status = "normal"
            ka_interp = "Низкий риск развития атеросклероза."

            if ater_coef > (ka_max + 1.0):
                ka_status = "critical"
                ka_interp = "ВЫСОКИЙ риск ИБС. Требуется терапия."
                has_critical = True
                if primary_specialist is None:
                    primary_specialist = "Кардиолог"
            elif ater_coef > ka_max:
                ka_status = "warning"
                ka_interp = "Умеренный риск атеросклероза. Рекомендована диета."
                has_warning = True
                if primary_specialist is None:
                    primary_specialist = "Кардиолог"

            detailed_results.append(TestParameterResult(
                parameter_name="Коэф. атерогенности (Расчетный)",
                user_value=ater_coef,
                normal_range=f"< {ka_max}",
                status=ka_status,
                interpretation=ka_interp
            ))

    if has_critical:
        final_status = "critical"
        msg = "Обнаружены КРИТИЧЕСКИЕ отклонения. Настоятельно рекомендуем записаться к врачу!"
        needs_doc = True
    elif has_warning:
        final_status = "warning"
        msg = "Есть отклонения от нормы. Рекомендуется плановая консультация."
        needs_doc = True
    else:
        final_status = "ok"
        msg = "Все показатели находятся в пределах возрастной нормы."
        needs_doc = False

    # Формируем список из одного элемента (или пустой, если все в норме)
    # чтобы не ломать схему List[str] в Pydantic и Android
    recommended_specialists_list = [primary_specialist] if primary_specialist else []

    end_time = time.perf_counter()
    processing_time = round((end_time - start_time) * 1000, 2)

    return MedicalTestResponse(
        status=final_status,
        message=msg,
        results=detailed_results,
        needs_doctor=needs_doc,
        recommended_specialists=recommended_specialists_list,
        processing_time_ms=processing_time
    )
