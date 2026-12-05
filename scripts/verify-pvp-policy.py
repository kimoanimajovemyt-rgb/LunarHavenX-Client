#!/usr/bin/env python3
"""Verifica se a política PvP e suas referências permanecem documentadas.

Isto é uma checagem de governança/documentação, não um detector de cheats
nem uma prova de comportamento seguro em runtime.
"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
POLICY = ROOT / "docs" / "PVP-FAIR-PLAY.md"
SPEC = ROOT / "LunarHavenX-1.0.0" / "docs" / "PVP-CLIENT-ESPECIFICACAO.md"
ANDROID = ROOT / "LunarHavenX-Android" / "README.md"
ROOT_README = ROOT / "README.md"

required_sections = [
    "## Princípio do produto",
    "## Inspirações de produto",
    "## Permitido",
    "## Proibido",
    "## Regras técnicas obrigatórias",
    "## Critérios de aceitação para cada recurso PvP",
]
required_references = ["Lunar Client", "Badlion Client", "CMPACK Client"]
required_prohibitions = [
    "autoclicker", "macros de combate", "aim assist", "reach",
    "hitboxes alteradas", "knockback", "cooldowns", "X-ray",
    "radar de jogadores ocultos", "bypass de anticheat",
]

errors = []

def read(path: Path) -> str:
    if not path.is_file():
        errors.append(f"Arquivo obrigatório ausente: {path.relative_to(ROOT)}")
        return ""
    return path.read_text(encoding="utf-8")

policy = read(POLICY)
spec = read(SPEC)
android = read(ANDROID)
readme = read(ROOT_README)

for section in required_sections:
    if section not in policy:
        errors.append(f"Política sem seção obrigatória: {section}")

for reference in required_references:
    if reference not in policy:
        errors.append(f"Referência de inspiração ausente: {reference}")

for prohibition in required_prohibitions:
    if prohibition.lower() not in policy.lower():
        errors.append(f"Proibição não documentada: {prohibition}")

for label, document in [
    ("especificação do cliente PvP", spec),
    ("README Android", android),
    ("README principal", readme),
]:
    if "PVP-FAIR-PLAY.md" not in document:
        errors.append(f"{label} não aponta para a política oficial")

if errors:
    print("VERIFICAÇÃO DA POLÍTICA PvP: FALHOU")
    for error in errors:
        print(f"- {error}")
    sys.exit(1)

print("VERIFICAÇÃO DA POLÍTICA PvP: OK")
print("Referências confirmadas: Lunar Client, Badlion Client e CMPACK Client")
print("Seções de fair play e links da política presentes.")
print("Nota: esta verificação não analisa bytecode nem prova segurança em jogo.")
