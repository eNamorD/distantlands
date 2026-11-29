#!/usr/bin/env python3
"""Deterministic source-boundary checks for the modular monolith."""

from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
PRODUCTION_ROOTS = (
    ROOT / "src/main/scala",
    ROOT / "frontend/src/main/scala",
    ROOT / "shared/src/main/scala",
)

# The hard limit docs/architecture/codebase-structure.md sets for a Scala
# source file. This is the only place the number is written: the
# "stays at or below" tests in BackendArchitectureSuite read this
# declaration, so keep the name and the assignment on one line.
MAX_SCALA_FILE_LINES = 800


def scala_sources(root: Path):
    return sorted(root.rglob("*.scala"))


def relative(path: Path) -> str:
    return path.relative_to(ROOT).as_posix()


errors = []
STRUCTURE = "docs/architecture/codebase-structure.md"
sources = [path for root in PRODUCTION_ROOTS for path in scala_sources(root)]

for path in sources:
    line_count = len(path.read_text(encoding="utf-8").splitlines())
    if line_count > MAX_SCALA_FILE_LINES:
        errors.append(f"{relative(path)}:{line_count}: production Scala file "
                      f"exceeds {MAX_SCALA_FILE_LINES} lines; split it by reason "
                      f"to change, not by squeezing lines ({STRUCTURE}, "
                      '"Grouping and size")')

forbidden_imports = {
    "src/main/scala/distantlands/model": (
        "application", "gameplay", "persistence", "serialization", "server"
    ),
    "src/main/scala/distantlands/gameplay": (
        "application", "persistence", "presentation", "protocol",
        "serialization", "server"
    ),
    "src/main/scala/distantlands/application": (
        "persistence", "serialization", "server"
    ),
    # Actions are the engine's procedures; powers contribute to them through
    # power windows (docs/architecture/gameplay-modules.md).
    "src/main/scala/distantlands/gameplay/actions": ("gameplay.powers",),
    "src/main/scala/distantlands/catalog": (
        "application", "gameplay", "persistence", "serialization", "server"
    ),
}
# Known exceptions, each a file and the one import it may keep. The attack
# line counts skull faces as the chosen plans score them, which only the
# plan cards know (ROADMAP "Campaign notes read the attack rules").
allowed_imports = {
    "src/main/scala/distantlands/gameplay/actions/campaign/CampaignNotes.scala":
        "import distantlands.gameplay.powers.campaign.AttackScore\n",
}
for prefix, packages in forbidden_imports.items():
    root = ROOT / prefix
    needles = tuple(f"import distantlands.{package}" for package in packages)
    for path in scala_sources(root):
        text = path.read_text(encoding="utf-8")
        text = text.replace(allowed_imports.get(relative(path), "\0"), "")
        for needle in needles:
            if needle in text:
                errors.append(f"{relative(path)}: forbidden inward dependency: "
                              f"{needle}; move the code to the package that owns "
                              f"it, or pass the value in ({STRUCTURE}, "
                              '"Ownership and dependency direction")')

# The frontend renders projections over the shared protocol and never
# imports gameplay, application or server rules; the shared protocol
# imports nothing but itself (docs/architecture/codebase-structure.md).
# One exception: build.sbt grafts three `model` files into the Scala.js
# build, and `distantlands.model.PlayerColor` from them is the one model
# name the frontend and the shared protocol reference, by import or fully
# qualified. Any other `distantlands.<package>` reference, in an import or
# written out in full, is a violation.
GRAFTED_MODEL_FILES = ("Identity.scala", "PlayerColor.scala", "Resources.scala")
SHARED_MODEL_NAMES = {"PlayerColor"}
build_sbt = (ROOT / "build.sbt").read_text(encoding="utf-8")
for grafted in GRAFTED_MODEL_FILES:
    if f'"model" / "{grafted}"' not in build_sbt:
        errors.append(f"build.sbt: no longer grafts model/{grafted} into the "
                      "frontend; revisit the frontend gate's model exception")

# `distantlands.art`, `distantlands.chronicles`, `distantlands.log`,
# `distantlands.player-aid` and `distantlands.table` are browser storage keys,
# not packages.
qualified_reference = re.compile(
    r"\bdistantlands\.(?!(?:art|chronicles|log|player-aid|table)\b)([A-Za-z0-9_]+)(?:\.([A-Za-z0-9_]+))?")
# `import distantlands.{application, model => m}` names packages inside the
# braces, where the pattern above cannot see them.
brace_group_import = re.compile(r"\bimport\s+distantlands\.\{([^}]*)\}")


def outward_references(path: Path, allowed_packages: tuple[str, ...]):
    """Each (line number, package) naming a package outside `allowed_packages`,
    except the sanctioned model names."""
    for line_number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        for group in brace_group_import.finditer(line):
            for item in group.group(1).split(","):
                package = item.strip().split("=>")[0].strip().split(".")[0]
                if package and package not in allowed_packages:
                    yield line_number, package
        for match in qualified_reference.finditer(line):
            package, member = match.group(1), match.group(2)
            if package in allowed_packages:
                continue
            if package == "model" and member in SHARED_MODEL_NAMES:
                continue
            yield line_number, package


for path in scala_sources(ROOT / "frontend/src/main/scala"):
    for line_number, package in outward_references(path, ("frontend", "protocol")):
        errors.append(f"{relative(path)}:{line_number}: frontend references "
                      f"{package}; it reads only the shared protocol, so carry "
                      f"what it needs in a projection DTO ({STRUCTURE}, "
                      '"Ownership and dependency direction")')

for path in scala_sources(ROOT / "shared/src/main/scala"):
    for line_number, package in outward_references(path, ("protocol",)):
        errors.append(
            f"{relative(path)}:{line_number}: shared protocol references "
            f"{package}; keep wire DTOs self-contained and map domain values at "
            f'the application edge ({STRUCTURE}, "Shared protocol and adapter ports")'
        )

printed_text = re.compile(r"\.text\b")
for path in scala_sources(ROOT / "src/main/scala/distantlands/gameplay"):
    text = path.read_text(encoding="utf-8")
    if "rulesText" in text:
        errors.append(f"{relative(path)}: gameplay must not inspect catalog "
                      f"rulesText; write the rule as a typed power under "
                      f'gameplay/powers/ ({STRUCTURE}, "Sources of truth")')
    if printed_text.search(text):
        errors.append(f"{relative(path)}: gameplay must not read printed power "
                      f"text; write the rule as a typed power under "
                      f'gameplay/powers/ ({STRUCTURE}, "Sources of truth")')

legacy_patterns = {
    r"\bdistantlands\.setup\b": "legacy setup package",
    r"\bSetupEventWire\b": "deleted setup wire",
    r"\bSetupState\b": "deleted bounded setup aggregate",
    r"\bBeginSetup\b": "deleted bounded setup command",
    r"\bBrowserMemory\w*\b": "deleted browser-memory stack",
}
for path in sources:
    text = path.read_text(encoding="utf-8")
    for pattern, label in legacy_patterns.items():
        if re.search(pattern, text):
            errors.append(f"{relative(path)}: contains {label}; it was "
                          "deleted, so build on what replaced it instead of "
                          "bringing it back")

definition = re.compile(r"\s*(?:sealed trait|final case class)\s+([A-Za-z0-9_]+)")
shared_only = {
    "GameProjection", "SetupPlayerProjection", "CardDetailsProjection",
    "PlayerBoardProjection",
    "FirstGameBootstrapRequest", "BootstrapParticipantRequest",
}
for path in sources:
    for line_number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        match = definition.match(line)
        if match and match.group(1) in shared_only and "shared/src/main" not in relative(path):
            errors.append(
                f"{relative(path)}:{line_number}: duplicate shared DTO "
                f"{match.group(1)}; import the one in shared/src/main instead"
            )

command_definition = re.compile(
    r"\s*(?:sealed trait|final case class)\s+(GameIntent|GameCommand)(?:\s|\()"
)
for path in sources:
    rel = relative(path)
    if rel.endswith("application/GameCommands.scala") or "shared/src/main" in rel:
        continue
    for line_number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if command_definition.match(line):
            errors.append(f"{rel}:{line_number}: duplicate command vocabulary; "
                          "GameIntent and GameCommand live only in "
                          "application/GameCommands.scala and the shared "
                          "protocol, so extend those")

# Powers read their cards from card objects (ROADMAP standing rules; the
# card classes design of 2026-10-01), and a power that looks other cards up
# (another card's suit, a site's capacity, a relic's defense) reads the
# catalog the walker hands it: `PowerCtx.catalog`, or the `catalog` its
# phase-power or restriction hook takes. No power class holds a `catalog:
# ExecutableCatalog` constructor parameter or offers a `forCatalog`
# constructor; the only files allowed one are the context records listed
# here, each with its reason.
POWERS_ROOT = "src/main/scala/distantlands/gameplay/powers"
catalog_parameter = re.compile(
    r"(?:class|trait|object)\s+\w+[^\n(]*\(\s*catalog: ExecutableCatalog"
    r"|def forCatalog\b|def catalog: ExecutableCatalog")
catalog_holders = {
    "campaign/PlanContext.scala": "context records: the catalog a plan reads, as PowerCtx carries it",
}
for path in scala_sources(ROOT / POWERS_ROOT):
    rel = relative(path)[len(POWERS_ROOT) + 1:]
    if catalog_parameter.search(path.read_text(encoding="utf-8")):
        if rel not in catalog_holders:
            errors.append(f"{relative(path)}: a power holds the catalog or "
                          "offers forCatalog; read it from PowerCtx or the "
                          "hook's catalog")
    elif rel in catalog_holders:
        errors.append(f"{relative(path)}: listed as holding the catalog but "
                      "no longer does; drop its entry from check-architecture.py")

# Oath's operation vocabulary is a union of sealed operation families
# (docs/superpowers/specs/2026-11/2026-11-12-operation-families-design.md).
# Only the family files extend OperationBase: a class that extends it
# anywhere else would be neither a family case nor a CoreOperation, and the
# walker would treat it as a control node.
MODEL_ROOT = "src/main/scala/distantlands/model"
OPERATION_FAMILY_FILES = {
    f"{MODEL_ROOT}/{family}.scala" for family in (
        "PieceOperation", "ResourceOperation", "CardOperation",
        "DiceOperation", "TurnOperation", "ChronicleOperation")
}
operation_base_extension = re.compile(
    r"\b(?:extends|with)\s+OperationBase\b|,\s*OperationBase\b")
for path in sources:
    rel = relative(path)
    if rel in OPERATION_FAMILY_FILES:
        continue
    # The whole text, not line by line: an `extends` clause may wrap.
    text = path.read_text(encoding="utf-8")
    for found in operation_base_extension.finditer(text):
        line_number = text.count("\n", 0, found.start()) + 1
        errors.append(f"{rel}:{line_number}: only an operation family "
                      "file may extend OperationBase; add the case to one of "
                      "OPERATION_FAMILY_FILES (" + STRUCTURE + ', "Operation")')
for family_file in sorted(OPERATION_FAMILY_FILES):
    if not (ROOT / family_file).is_file():
        errors.append(f"{family_file}: listed as an operation family file "
                      "but missing; update OPERATION_FAMILY_FILES in "
                      "check-architecture.py")

if errors:
    print("architecture check failed:")
    for error in sorted(set(errors)):
        print(f"- {error}")
    sys.exit(1)

print(f"architecture check passed: {len(sources)} production Scala files")
