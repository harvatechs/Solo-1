# Contributing to Solo-1

Welcome to **Solo-1** by **Asimov Super Intelligence**! We welcome contributions to the Python SDK, multi-language integration guides, DSP optimizations, benchmarks, and documentation.

---

## Development Setup

```bash
git clone <your-fork-url>
cd Model
python -m venv .venv
# Linux/macOS: source .venv/bin/activate
# Windows: .venv\Scripts\activate
pip install -e ".[dev]"
```

Run the full test suite before making changes:

```bash
pytest tests/test_solo1.py -v
```

---

## Code & Engineering Standards

1. **Python Compatibility**: Target Python `>= 3.9` (`typing.Optional`, `typing.List`, `from __future__ import annotations`).
2. **Vectorized DSP**: Avoid per-sample Python loops in `src/solo1/dsp.py`; keep STFT/iSTFT, ERB projections, and mastering vectorized in NumPy/SciPy.
3. **Zero-Regression Tests**: Every bug fix or feature in `src/solo1/` must include a corresponding unit/integration test in `tests/test_solo1.py`.
4. **Documentation**: Update `docs/DEVELOPER_GUIDE.md` or `docs/INTEGRATIONS.md` when adding or changing public APIs, CLI flags, or language bindings.

---

## Pull Request Process

1. Fork the repository and create a feature branch (`git checkout -b feat/your-feature`).
2. Ensure all tests pass (`pytest tests/test_solo1.py -v`) and code is clean and well-documented.
3. Submit a concise Pull Request describing the problem, your solution, and verification results.

---

## Licensing of Contributions

By submitting a contribution to Solo-1, you agree that your contributions are licensed under the **Apache License, Version 2.0** (see [LICENSE](LICENSE)), as specified in Section 5 of the Apache-2.0 License.
