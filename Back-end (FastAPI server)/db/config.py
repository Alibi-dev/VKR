from pydantic_settings import BaseSettings, SettingsConfigDict

class Settings(BaseSettings):
    POSTGRES_USER: str = 'user'
    POSTGRES_PASSWORD: str = 'password'
    POSTGRES_DB: str = 'database'
    POSTGRES_HOST: str = 'localhost'
    POSTGRES_PORT: str = '5432'
    SECRET_KEY: str = 'secretkey'
    ALGORITHM: str = 'HS256'
    ACCESS_TOKEN_EXPIRE_MINUTES: int = 15
    REFRESH_TOKEN_EXPIRE_DAYS: int = 14

    @property
    def gets_db_url(self):
        return (
            f"postgresql+psycopg2://{self.POSTGRES_USER}:{self.POSTGRES_PASSWORD}"
            f"@{self.POSTGRES_HOST}:{self.POSTGRES_PORT}/{self.POSTGRES_DB}"
        )

    @property
    def gets_algorithm(self):
        return self.ALGORITHM

    @property
    def gets_secretkey(self):
        return self.SECRET_KEY

    @property
    def gets_access_token_expire_minutes(self):
        return self.ACCESS_TOKEN_EXPIRE_MINUTES

    @property
    def gets_refresh_token_expire_days(self):
        return self.REFRESH_TOKEN_EXPIRE_DAYS

    model_config = SettingsConfigDict(env_file=".env") # Load environment variables from a .env file


settings = Settings()
