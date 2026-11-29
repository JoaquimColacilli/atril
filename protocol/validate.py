import json
import sys
from pathlib import Path

from jsonschema import Draft202012Validator, FormatChecker

ROOT = Path(__file__).resolve().parent / "v1"
SCHEMAS = {
    "hello": "hello.schema.json",
    "pair-request": "pair-request.schema.json",
    "pair-response": "pair-response.schema.json",
    "problem": "problem.schema.json",
    "state": "state.schema.json",
}


def schema_for(fixture: Path) -> Path:
    for prefix, schema in sorted(SCHEMAS.items(), key=lambda item: -len(item[0])):
        if fixture.stem == prefix or fixture.stem.startswith(prefix + "-"):
            return ROOT / "schema" / schema
    raise SystemExit(f"sin schema para {fixture.name}")


def host_rules(fixture: Path, data) -> list[str]:
    show = data.get("show") if fixture.stem.startswith("state-") else None
    if show is not None and "screen" not in show["current"]:
        return ["FAIL {} [show/current]: el host siempre manda 'screen' (ruta o null)".format(fixture.name)]
    return []


def main() -> int:
    failures = 0
    for schema_path in sorted((ROOT / "schema").glob("*.schema.json")):
        Draft202012Validator.check_schema(json.loads(schema_path.read_text(encoding="utf-8")))
    fixtures = sorted((ROOT / "fixtures").glob("*.json"))
    for fixture in fixtures:
        schema = json.loads(schema_for(fixture).read_text(encoding="utf-8"))
        validator = Draft202012Validator(schema, format_checker=FormatChecker())
        data = json.loads(fixture.read_text(encoding="utf-8"))
        errors = sorted(validator.iter_errors(data), key=str)
        for error in errors:
            failures += 1
            path = "/".join(str(p) for p in error.absolute_path)
            print(f"FAIL {fixture.name} [{path}]: {error.message}")
        problems = host_rules(fixture, data)
        for problem in problems:
            failures += 1
            print(problem)
        if not errors and not problems:
            print(f"ok   {fixture.name}")
    print(f"{len(fixtures)} fixtures, {failures} errores")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
