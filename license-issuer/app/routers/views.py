"""Read-only views: license list, detail, download, audit log, and key status.

The keys page only ever shows keyId, public key fingerprint, and active flag —
private key material is never rendered or served.
"""
from __future__ import annotations

from fastapi import APIRouter, Request
from fastapi.responses import Response

from app.webutil import (
    render_page,
    page_context,
    require_user,
)

router = APIRouter()


@router.get("/licenses")
async def licenses_page(request: Request):
    user = require_user(request)
    templates = request.app.state.templates
    licenses = request.app.state.store.list_licenses()
    return render_page(templates, 
        "licenses.html",
        page_context(request, user) | {"licenses": licenses},
    )


@router.get("/licenses/{license_id}")
async def license_detail(request: Request, license_id: str):
    user = require_user(request)
    templates = request.app.state.templates
    license_row = request.app.state.store.get_license(license_id)
    if license_row is None:
        return render_page(templates, 
            "error.html",
            page_context(request, user) | {"message": "授权记录不存在。"},
            status_code=404,
        )
    return render_page(templates, 
        "license_detail.html",
        page_context(request, user) | {"license": license_row},
    )


@router.get("/licenses/{license_id}/download")
async def license_download(request: Request, license_id: str):
    user = require_user(request)
    store = request.app.state.store
    license_row = store.get_license(license_id)
    templates = request.app.state.templates
    if license_row is None:
        return render_page(templates, 
            "error.html",
            page_context(request, user) | {"message": "授权记录不存在。"},
            status_code=404,
        )
    client_ip = request.client.host if request.client else "unknown"
    store.add_audit(
        "license.downloaded",
        user,
        {"licenseId": license_id, "ip": client_ip},
    )
    filename = f"{license_id}.sllicense"
    body = license_row["envelope_json"]
    if not body.endswith("\n"):
        body += "\n"
    return Response(
        content=body,
        media_type="application/octet-stream",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )


@router.get("/licenses/{license_id}/download/credentials")
async def license_credentials_download(request: Request, license_id: str):
    """Download the deployment-administrator credentials file that pairs with
    the first certificate (empty-baseline delivery, 2026-12-23). The payload
    carries only the bcrypt hash; this file carries the one-time plaintext and
    must reach the customer through a channel separate from the license file."""
    user = require_user(request)
    store = request.app.state.store
    license_row = store.get_license(license_id)
    templates = request.app.state.templates
    if license_row is None:
        return render_page(templates,
            "error.html",
            page_context(request, user) | {"message": "授权记录不存在。"},
            status_code=404,
        )
    admin_phone = license_row.get("admin_phone") or ""
    one_time_password = license_row.get("admin_one_time_password") or ""
    if not admin_phone or not one_time_password:
        return render_page(templates,
            "error.html",
            page_context(request, user)
            | {"message": "该授权未携带管理员引导信息（续期证书不包含管理员凭据）。"},
            status_code=404,
        )
    client_ip = request.client.host if request.client else "unknown"
    store.add_audit(
        "license.credentials_downloaded",
        user,
        {"licenseId": license_id, "ip": client_ip},
    )
    body = (
        "SmartLivestock 部署管理员凭据（与授权文件配套交付）\n"
        f"授权编号: {license_id}\n"
        f"管理员手机号: {admin_phone}\n"
        f"一次性初始密码: {one_time_password}\n"
        "\n"
        "说明:\n"
        "1. 首次登录将强制修改密码；本文件与 .sllicense 授权文件分开交付。\n"
        "2. 请通过电话/纸质等独立渠道转交客户，不要与授权文件放在同一压缩包。\n"
        "3. 本文件泄露后无法撤回，请妥善保管并在转交后销毁本地副本。\n"
    )
    filename = f"{license_id}-credentials.txt"
    return Response(
        content=body,
        media_type="text/plain; charset=utf-8",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )


@router.get("/audit")
async def audit_page(request: Request):
    user = require_user(request)
    templates = request.app.state.templates
    entries = request.app.state.store.list_audit()
    return render_page(templates, 
        "audit.html",
        page_context(request, user) | {"entries": entries},
    )


@router.get("/keys")
async def keys_page(request: Request):
    user = require_user(request)
    templates = request.app.state.templates
    active_key = request.app.state.active_key
    keys = [
        {
            "keyId": active_key.key_id,
            "publicKeyFingerprint": active_key.public_key_fingerprint,
            "publicKeyB64": active_key.public_key_b64,
            "active": True,
        }
    ]
    return render_page(templates, 
        "keys.html",
        page_context(request, user) | {"keys": keys},
    )
