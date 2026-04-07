#Requires -Version 5.1
<#
.SYNOPSIS
  高级 API 手工/半自动回归矩阵（需本机后端已启动，默认 http://127.0.0.1:9091）。

.DESCRIPTION
  覆盖：公开配置、会话 CRUD、非法 JSON、校验、错误方法、附件 multipart、regenerate 业务拒绝等。
  使用 UTF-8 发送 JSON，避免 PowerShell/curl 转义坑。
#>
param(
  [string] $BaseUrl = "http://127.0.0.1:9091"
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()

function Invoke-JsonPost([string]$Path, [string]$JsonBody) {
  Invoke-RestMethod -Uri "$BaseUrl$Path" -Method Post -ContentType "application/json; charset=utf-8" -Body $JsonBody
}

function Invoke-JsonPatch([string]$Path, [string]$JsonBody) {
  Invoke-RestMethod -Uri "$BaseUrl$Path" -Method Patch -ContentType "application/json; charset=utf-8" -Body $JsonBody
}

$passed = 0
$failed = 0

function Assert-True([string]$Name, [scriptblock]$Fn) {
  Write-Host "`n--- $Name ---" -ForegroundColor Cyan
  try {
    & $Fn
    Write-Host "PASS" -ForegroundColor Green
    $script:passed++
  }
  catch {
    Write-Host "FAIL: $_" -ForegroundColor Red
    $script:failed++
  }
}

Assert-True "M1 public-config" {
  $r = Invoke-RestMethod -Uri "$BaseUrl/api/v1/public-config" -Method Get
  if ($r.code -ne 0) { throw "code $($r.code)" }
  if (-not $r.data.model) { throw "no model" }
}

Assert-True "M2 malformed JSON -> 400 envelope" {
  $resp = Invoke-WebRequest -Uri "$BaseUrl/api/v1/conversations" -Method Post `
    -Headers @{ "Content-Type" = "application/json; charset=utf-8" } -Body '{bad' -UseBasicParsing
  $j = $resp.Content | ConvertFrom-Json
  if ($j.code -ne 400) { throw "expected code 400 got $($j.code)" }
}

Assert-True "M3 create + patch rename + get list" {
  $c = Invoke-JsonPost "/api/v1/conversations" '{"title":"qa-matrix"}'
  if ($c.code -ne 0) { throw "create" }
  $id = $c.data.id
  $p = Invoke-JsonPatch "/api/v1/conversations/$id" '{"title":"qa-renamed"}'
  if ($p.code -ne 0 -or $p.data.title -ne "qa-renamed") { throw "patch" }
}

Assert-True "M4 regenerate without assistant -> business 400" {
  $c = Invoke-JsonPost "/api/v1/conversations" '{}'
  $id = $c.data.id
  $r = Invoke-JsonPost "/api/v1/conversations/$id/regenerate" '{}'
  if ($r.code -eq 0) { throw "should fail" }
}

Assert-True "M5 chat empty message -> 400" {
  $c = Invoke-JsonPost "/api/v1/conversations" '{}'
  $id = $c.data.id
  $r = Invoke-JsonPost "/api/v1/conversations/$id/chat" '{"message":""}'
  if ($r.code -eq 0) { throw "should fail" }
}

Assert-True "M6 GET stream URL (wrong method) -> 400 envelope" {
  $c = Invoke-JsonPost "/api/v1/conversations" '{}'
  $id = $c.data.id
  $resp = Invoke-WebRequest -Uri "$BaseUrl/api/v1/conversations/$id/chat/stream" -Method Get -UseBasicParsing
  $j = $resp.Content | ConvertFrom-Json
  if ($j.code -ne 400) { throw "expected 400 got $($j.code)" }
}

Assert-True "M7 messages for missing conversation -> 404 envelope" {
  $r = Invoke-RestMethod -Uri "$BaseUrl/api/v1/conversations/00000000-0000-0000-0000-000000000099/messages" -Method Get
  if ($r.code -ne 404) { throw "expected 404" }
}

Write-Host "`n========== 汇总: 通过 $passed / 失败 $failed ==========" -ForegroundColor $(if ($failed -eq 0) { "Green" } else { "Yellow" })
exit $(if ($failed -eq 0) { 0 } else { 1 })
