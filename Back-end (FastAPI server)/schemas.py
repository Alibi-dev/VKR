from pydantic import BaseModel
from datetime import date, time
from typing import Optional, List, Dict

class UserCreate(BaseModel):
    username: str
    email: str
    password: str

class UserLogin(BaseModel):
    username: str
    password: str

class UserResponse(BaseModel):
    id: int
    username: str
    email: str
    avatar: str | None = None
    gender: str | None = None
    birth_date: date | None = None
    class Config:
        from_attributes = True

class UserUpdate(BaseModel):
    gender: str | None = None
    birth_date: date | None = None

class TokenPair(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str

class TokenRefreshRequest(BaseModel):
    refresh_token: str

class DoctorCreate(BaseModel):
    full_name: str
    specialization: str

class DoctorResponse(BaseModel):
    id: int
    full_name: str
    specialization: str
    class Config:
        from_attributes = True

class AppointmentSlotResponse(BaseModel):
    id: int
    doctor_id: int
    slot_date: date
    slot_time: time
    is_available: bool
    doctor_name: Optional[str] = None

    class Config:
        from_attributes = True

class BookingRequest(BaseModel):
    slot_id: int

class SlotCreate(BaseModel):
    doctor_id: int
    slot_date: date
    slot_time: time

# структуры данных для анализов
class MedicalTestRequest(BaseModel):
    test_type: str
    age: int
    gender: str
    parameters: Dict[str, float]

class TestParameterResult(BaseModel):
    parameter_name: str
    user_value: float
    normal_range: str
    status: str
    interpretation: str

class MedicalTestResponse(BaseModel):
    status: str
    message: str
    results: List[TestParameterResult]
    needs_doctor: bool
    recommended_specialists: List[str] = []
    processing_time_ms: Optional[float] = None
