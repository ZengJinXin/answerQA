#Requires -Version 5.1
<#
.SYNOPSIS
  登录 GitHub CLI 后，创建仓库 questionAnswering 并推送当前 main 分支。

.DESCRIPTION
  需已安装：Git（本机 D:\Program Files\Git）、GitHub CLI（winget 安装后通常在 C:\Program Files\GitHub CLI\gh.exe）。
  首次请先执行：gh auth login（浏览器或设备码完成授权）。
#>
$ErrorActionPreference = "Stop"

$gitCandidates = @(
  "D:\Program Files\Git\cmd\git.exe",
  "D:\Program Files\Git\bin\git.exe"
)
$git = $gitCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $git) { throw "未找到 git.exe，请检查 Git 安装路径。" }

$ghCandidates = @(
  "C:\Program Files\GitHub CLI\gh.exe",
  "${env:ProgramFiles}\GitHub CLI\gh.exe"
)
$gh = $ghCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $gh) { throw "未找到 gh.exe，请执行: winget install GitHub.cli" }

$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

& $gh auth status 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
  Write-Host "请先登录 GitHub（按提示在浏览器完成授权）：" -ForegroundColor Yellow
  & $gh auth login --hostname github.com --git-protocol https --web
}

Write-Host "创建远程仓库 questionAnswering（公开）并推送 main …" -ForegroundColor Cyan
& $gh repo create questionAnswering --public --source . --remote origin --push
if ($LASTEXITCODE -ne 0) {
  throw "gh repo create 失败。若仓库已存在，可改为: git remote add origin <url>; git push -u origin main"
}

Write-Host "完成。仓库地址示例: https://github.com/<你的用户名>/questionAnswering" -ForegroundColor Green
