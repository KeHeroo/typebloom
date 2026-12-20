# TypeBloom (LSPosed Module)

Moduł LSPosed dodający płynne animacje pisania w polach tekstowych (`EditText`) na Androidzie (w tym Samsung One UI 9.0 / S26 Ultra):
- **Elastyczny kursor (Elastic Pill Cursor)** z efektem rozciągania przy szybkim przesuwaniu i płynnym miganiem.
- **Animacja pojawiania się liter (Typing Bloom)** oraz falowe wklejanie ze schowka (**Clipboard Paste Wave**).
- **Mnożnik combo (`x2`, `x3`, `x4`...)** obok kursora z pełną konfiguracją koloru, rozmiaru i progu.
- **Cząsteczki usuwania (Erase & Select-Clear Dust)** przy Backspace, przytrzymaniu kasowania i czyszczeniu zaznaczenia.
- **Wybór aplikacji** wewnątrz modułu + podgląd na żywo + własny próbnik kolorów.

## Kompilacja na GitHub Actions
1. Wgraj zawartość tego projektu do repozytorium na GitHubie (może być prywatne).
2. Wejdź w zakładkę **Actions** -> **Build TypeBloom APK** -> **Run workflow**.
3. Po ok. 2-3 minutach pobierz gotowy plik `.apk` z sekcji **Artifacts**.

## Instalacja w LSPosed
1. Zainstaluj pobrane APK.
2. Otwórz **LSPosed Manager** -> **Moduły** -> włącz **TypeBloom**.
3. Na liście **Scope** w LSPosed zaznacz aplikacje, w których chcesz mieć animacje (np. Telegram, WhatsApp, Wiadomości, Notatki) — opcjonalnie też samą aplikację TypeBloom, aby zobaczyć status "Aktywny".
4. Zrestartuj wybrane aplikacje (wymuś zatrzymanie lub uruchom ponownie).
