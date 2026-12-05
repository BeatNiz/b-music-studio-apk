$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
$env:JAVA_HOME=(Get-ChildItem "$env:USERPROFILE\.jdks" -Directory -Filter 'ms-17*' | Sort-Object Name -Descending | Select-Object -First 1).FullName
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
$sdk="$env:LOCALAPPDATA\Android\Sdk"
$bt="$sdk\build-tools\34.0.0"
$api="$sdk\platforms\android-36\android.jar"
function Run($exe,$argv){ & $exe @argv; if($LASTEXITCODE){throw "Error en $exe ($LASTEXITCODE)"} }
New-Item -Force -Type Directory .build/classes,.build/dex,.build/generated,entrega | Out-Null
# Drop obsolete compiler outputs when anonymous classes or sources change.
$classesRoot=(Resolve-Path -LiteralPath '.build/classes').Path
Get-ChildItem -LiteralPath $classesRoot -File -Recurse -Filter '*.class' | ForEach-Object {
    if(!$_.FullName.StartsWith($classesRoot+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)){
        throw "Salida de compilación inesperada"
    }
    Remove-Item -LiteralPath $_.FullName
}

Run python @('tools/demo.py')
Run "$bt\aapt.exe" @('package','-f','-m','-J','.build/generated','-M','AndroidManifest.xml','-I',$api,'-S','res')
Run python @('tools/android_audio_runtime.py','--classpath')
Run javac (@('--release','8','-encoding','UTF-8','-classpath',($api+';lib/jlayer-1.0.1.jar;.build/android-media/ort.jar;lib/mididriver/classes.jar;lib/fluidsynth/jna.jar'),'-d','.build/classes')+@((Get-ChildItem src,.build/generated -Recurse -Filter *.java).FullName))
Run jar @('cf','.build/classes.jar','-C','.build/classes','.')
Run "$sdk\build-tools\36.0.0\d8.bat" @('--min-api','30','--lib',$api,'--output','.build/dex','.build/classes.jar','lib/jlayer-1.0.1.jar','.build/android-media/ort.jar','lib/mididriver/classes.jar','lib/fluidsynth/jna.jar')
Run "$bt\aapt.exe" @('package','-f','-M','AndroidManifest.xml','-I',$api,'-S','res','-A','assets','-0','wav','-F','.build/base.apk')
Run python @('-c', 'import zipfile; j=zipfile.ZipFile("lib/jlayer-1.0.1.jar"); a=zipfile.ZipFile(".build/base.apk","a"); [a.writestr(n,j.read(n)) for n in j.namelist() if n.endswith(".ser")]; a.close()')
Push-Location .build/dex
try {Run "$bt\aapt.exe" @('add','../base.apk','classes.dex')} finally {Pop-Location}
Run python @('tools/android_audio_runtime.py','.build/base.apk')
Run "$bt\zipalign.exe" @('-f','4','.build/base.apk','.build/aligned.apk')
$productionDir=Join-Path $PSScriptRoot 'firma-local'
if(Test-Path -LiteralPath $productionDir){
    $key=Join-Path $productionDir 'B-Music-Studio.p12'
    $secret=Get-Content -LiteralPath (Join-Path $productionDir 'acceso.dpapi') -Raw | ConvertTo-SecureString
    try {
        $env:BMS_RELEASE_PASS=[System.Net.NetworkCredential]::new('',$secret).Password
        Run "$bt\apksigner.bat" @('sign','--ks',$key,'--ks-key-alias','bmusic','--ks-pass','env:BMS_RELEASE_PASS','--v1-signing-enabled','true','--v4-signing-enabled','false','--out','.build/tested.apk','.build/aligned.apk')
    } finally {Remove-Item Env:BMS_RELEASE_PASS -ErrorAction SilentlyContinue}
} else {
    $key='.build/prototipo.jks'
    if(!(Test-Path $key)){Run keytool @('-genkeypair','-alias','studio','-keystore',$key,'-storepass','android','-keypass','android','-keyalg','RSA','-keysize','2048','-validity','3650','-dname','CN=B-Music Studio Prototipo')}
    Run "$bt\apksigner.bat" @('sign','--ks',$key,'--ks-pass','pass:android','--v1-signing-enabled','true','--v4-signing-enabled','false','--out','.build/tested.apk','.build/aligned.apk')
}
Run "$bt\apksigner.bat" @('verify','--min-sdk-version','30','.build/tested.apk')
Copy-Item .build/tested.apk 'entrega/B-Music Studio.apk' -Force
if((Get-FileHash -LiteralPath '.build/tested.apk').Hash -ne (Get-FileHash -LiteralPath 'entrega/B-Music Studio.apk').Hash){
    throw "La copia final del APK no coincide"
}
foreach($outputFile in '.build/base.apk','.build/aligned.apk','.build/tested.apk'){
    Remove-Item -LiteralPath $outputFile
}
