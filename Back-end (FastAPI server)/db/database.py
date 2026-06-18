from sqlalchemy.orm import sessionmaker
from sqlalchemy import create_engine
from db.config import settings


engine = create_engine(
    url=settings.gets_db_url,
    echo=False,  #True,
    # pool_size=5,
    # max_overflow=10,
)

SessionLocal = sessionmaker(
    bind=engine,
    autocommit=False,
    autoflush=False,
)

def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
