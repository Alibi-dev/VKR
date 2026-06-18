from fastapi import Depends, HTTPException, status
from fastapi.security import APIKeyHeader

from passlib.context import CryptContext
from jose import JWTError, jwt
from datetime import datetime, UTC, timedelta, timezone
from sqlalchemy.orm import Session
import secrets

from db.database import SessionLocal
from db.models import User, RefreshToken
from db.config import settings

from db.database import get_db

algo = settings.gets_algorithm
secret = settings.gets_secretkey
access_expire_minutes = settings.gets_access_token_expire_minutes
refresh_expire_days = settings.gets_refresh_token_expire_days

pwd_context = CryptContext(schemes=["bcrypt"], deprecated="auto") # algorithm 'bcrypt' for hashing passwords


def get_password_hash(password):
    return pwd_context.hash(password)

def verify_password(plain_password, hashed_password):
    return pwd_context.verify(plain_password, hashed_password)

# Create JWT access token and refresh token
def create_access_token(data: dict):
    to_encode = data.copy()
    expire = datetime.now(UTC) + timedelta(minutes=access_expire_minutes)
    to_encode.update({"exp": expire, "type": "access"})
    return jwt.encode(to_encode, secret, algorithm=algo)

def create_db_refresh_token(user: User, db: Session):
    token = secrets.token_urlsafe(32)  # Randomly generate a secure token
    expires_at = datetime.now(UTC) + timedelta(days=refresh_expire_days)
    db_token = RefreshToken(
        user_id=user.id,
        token=token,
        expires_at=expires_at,
        revoked=False
    )
    db.add(db_token)
    db.commit()
    db.refresh(db_token)
    return token


def authenticate_user(db: Session, username: str, password: str):
    user = db.query(User).filter(User.username == username).first()
    if not user:
        return False
    if not verify_password(password, user.hashed_password):
        return False
    return user

def verify_refresh_token(db: Session, token: str):
    db_token = db.query(RefreshToken).filter(RefreshToken.token == token, RefreshToken.revoked == False).first()
    if not db_token or db_token.expires_at.replace(tzinfo=timezone.utc) < datetime.now(UTC):
        return None
    return db_token

def revoke_refresh_token(db: Session, db_token: RefreshToken):
    db_token.revoked = True
    db.commit()


api_key_scheme = APIKeyHeader(name="Authorization")
def get_current_user(
        api_key: str = Depends(api_key_scheme),
        db: Session = Depends(get_db)  # <--- ИСПРАВЛЕНО ЗДЕСЬ!
) -> User:
    credentials_exception = HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Could not validate credentials",
        headers={"WWW-Authenticate": "Bearer"},
    )

    if not api_key.startswith("Bearer "):
        raise credentials_exception
    token = api_key.replace("Bearer ", "")
    try:
        payload = jwt.decode(token, secret, algorithms=[algo])
        if payload.get("type") != "access":
            raise credentials_exception
        username: str = payload.get("sub")
        if username is None:
            raise credentials_exception
    except JWTError:
        raise credentials_exception

    user = db.query(User).filter(User.username == username).first()
    if user is None:
        raise credentials_exception
    return user