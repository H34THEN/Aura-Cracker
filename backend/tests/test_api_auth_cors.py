def test_health_unauthenticated(app_client):
    res = app_client.get("/api/health")
    assert res.status_code == 200
    body = res.json()
    assert body["status"] == "ok"
    assert body["auth_required"] is False


def test_desktop_local_allows_api_without_token(app_client):
    res = app_client.get("/api/settings")
    assert res.status_code == 200


def test_server_mode_requires_token(server_client):
    client, token = server_client
    missing = client.get("/api/settings")
    assert missing.status_code == 401

    bad = client.get(
        "/api/settings", headers={"Authorization": "Bearer wrong-token"}
    )
    assert bad.status_code == 401

    ok = client.get(
        "/api/settings", headers={"Authorization": f"Bearer {token}"}
    )
    assert ok.status_code == 200

    health = client.get("/api/health")
    assert health.status_code == 200
    assert health.json()["auth_required"] is True


def test_cors_configured_origin(app_client):
    res = app_client.options(
        "/api/settings",
        headers={
            "Origin": "http://localhost:5173",
            "Access-Control-Request-Method": "GET",
        },
    )
    assert res.status_code in (200, 204)
    assert (
        res.headers.get("access-control-allow-origin") == "http://localhost:5173"
    )


def test_cors_preflight_allowed_in_server_mode(server_client):
    client, _token = server_client
    res = client.options(
        "/api/settings",
        headers={
            "Origin": "http://127.0.0.1:5173",
            "Access-Control-Request-Method": "GET",
        },
    )
    assert res.status_code in (200, 204)
    assert res.headers.get("access-control-allow-origin") == "http://127.0.0.1:5173"


def test_cors_rejects_unknown_origin(app_client):
    res = app_client.get(
        "/api/settings", headers={"Origin": "https://evil.example"}
    )
    # Request may succeed but ACAO should not echo evil origin
    acao = res.headers.get("access-control-allow-origin")
    assert acao != "https://evil.example"


def test_v1_alias_settings(app_client):
    legacy = app_client.get("/api/settings")
    v1 = app_client.get("/api/v1/settings")
    assert legacy.status_code == 200
    assert v1.status_code == 200
    assert legacy.json() == v1.json()


def test_automation_routes_not_duplicated(app_client):
    """Smoke: consolidated automation endpoints respond."""
    status = app_client.get("/api/automation/status")
    assert status.status_code == 200
    clear = app_client.post("/api/automation/clear-session")
    assert clear.status_code == 200
    # OTP without live browser should fail gracefully (500) but route exists once
    otp = app_client.post("/api/automation/submit-otp", json={"otp": "000000"})
    assert otp.status_code in (200, 500)
