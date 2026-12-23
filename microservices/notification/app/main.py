"""Notification microservice - entry point.

Run: python -m app.main
The port comes from the PORT environment variable (8084 by default), so that the port
declared in Eureka is always the real one. Change it to run several instances.
"""
import logging
import os
from contextlib import asynccontextmanager

import py_eureka_client.eureka_client as eureka_client
from fastapi import FastAPI

from app.routers import notification

PORT = int(os.getenv("PORT", "8084"))

VERSION = "1.0.0"
BASE_URL = f"http://localhost:{PORT}"
EUREKA_SERVER = "http://localhost:8761/eureka"

logger = logging.getLogger("uvicorn.error")


@asynccontextmanager
async def lifespan(_: FastAPI):
    """Registers the instance in Eureka at startup and removes it at shutdown."""
    registered = False
    try:
        await eureka_client.init_async(
            eureka_server=EUREKA_SERVER,
            app_name="NOTIFICATION",
            instance_id=f"localhost:notification:{PORT}",  # unique per instance
            instance_host="localhost",
            instance_ip="127.0.0.1",
            instance_port=PORT,
            home_page_url=f"{BASE_URL}/",
            status_page_url=f"{BASE_URL}/info",
            health_check_url=f"{BASE_URL}/health",
        )
        registered = True
    except Exception as exc:  # the API stays available without Eureka
        logger.error("Eureka registration failed: %s", exc)
    yield
    if registered:
        await eureka_client.stop_async()


app = FastAPI(
    lifespan=lifespan,
    title="Notification Microservice API",
    version=VERSION,
    description=(
        "Notification microservice (Python / FastAPI, no database). "
        "Only the hello endpoint is implemented; the notification logic is to be developed by students."
    ),
    contact={"name": "Badia Abouhdid"},
    servers=[{"url": BASE_URL, "description": "Local"}],
    # Same URLs as the other microservices of the project
    docs_url="/swagger-ui",       # Swagger UI
    openapi_url="/v3/api-docs",   # OpenAPI JSON
    redoc_url="/redoc",           # alternative documentation
)

app.include_router(notification.router)


@app.get("/health", tags=["Monitoring"], summary="Health status of the service")
def health() -> dict:
    return {"status": "UP"}


@app.get("/info", tags=["Monitoring"], summary="Name and version of the service")
def info() -> dict:
    return {"app": {"name": "notification", "version": VERSION,
                    "description": "Microservice de gestion des notifications"}}


# TODO (students): if you add other routers, include them here.


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("app.main:app", host="0.0.0.0", port=PORT)
