# Checks the App Store listing fields in app-store-listing.md against Apple's character limits.
# Usage (from the repository root): powershell -File store/check_listing.ps1
$text = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'app-store-listing.md'), [Text.Encoding]::UTF8)
$limits = [ordered]@{ 'App name' = 30; 'Subtitle' = 30; 'Promotional text' = 170; 'Keywords' = 100; 'Description' = 4000; "What's New" = 4000 }
$failed = $false
foreach ($field in $limits.Keys) {
    $m = [regex]::Match($text, '## ' + [regex]::Escape($field) + '[^\n]*\n(?:[^`]*?)```\r?\n(.*?)\r?\n```', 'Singleline')
    if (-not $m.Success) { Write-Output "$field : not found"; $failed = $true; continue }
    $value = $m.Groups[1].Value -replace "`r", ''
    $n = $value.Length # UTF-16 units, like App Store Connect counts
    $ok = $n -le $limits[$field]
    if (-not $ok) { $failed = $true }
    Write-Output ("{0,-17} {1,5} / {2,-5} {3}" -f $field, $n, $limits[$field], $(if ($ok) { 'OK' } else { 'TOO LONG' }))
    if ($field -eq 'Keywords' -and $value -match ', ') { Write-Output '  keywords: remove the spaces after commas'; $failed = $true }
}
if ($failed) { exit 1 }
