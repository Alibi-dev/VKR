from db.models import metadata_obj
from db.database import engine


def create_tables():
    metadata_obj.create_all(engine)


