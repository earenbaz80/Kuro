# Contributing

Kuro has lots of different ways that you can contribute, even without knowing how to write code:

- Open an [issue](https://github.com/earenbaz80/Kuro/issues) on GitHub
- Submit bug reports or feature requests on [Kuro Issues](https://github.com/earenbaz80/Kuro/issues)
- Contribute to our [translation efforts](./dist/languages/README.md)

## Code Contributions

Kuro is free, open-source, copyleft software, licensed under the terms of the [GPLv3](https://www.gnu.org/licenses/gpl-3.0.en.html). You would do well to familiarize yourself with the GPL, [its FAQ](https://www.gnu.org/licenses/gpl-faq.html), and [free software as a concept](https://www.gnu.org/philosophy/free-sw.html) before contributing. If these terms are not acceptable to you, then you shouldn't contribute.

### Policies

- AI usage is allowed, but we reserve the right to close and rework your PR if you don't fully understand the changes you're making. Additionally:
  - As a common courtesy, please disclose your AI usage under the PR description, as `Assisted-by: <AI model> (<how it helped>)`.
  - All PR descriptions, issue bodies, and comments **must** be written by you, in your own words.
    - AI-written comments/descriptions/bodies are not only difficult for us to read, they also indicate to us that you did not put in the effort to actually understand your changes. These will be closed, deleted, or hidden without warning.
  - Spamming of low-effort AI-generated pull requests or issues is considered a [Human Effort Denial of Service](https://tiangolo.com/open-source/contributing/#human-effort-denial-of-service), and will result in you getting blocked from the repository on GitHub.
- Usage of any form of profanity or otherwise unsavory language is discouraged but not strictly disallowed.
- New code must follow the same style as the surrounding codebase. Exceptions may be granted in certain cases.
- Maintainers reserve the right to change your patches and pull requests at will. We will try to avoid this.
  - You should generally respect all decisions made by the [code owners](docs/CODEOWNERS) in your particular subsystem.
  - However, if you feel they are overstepping or are incorrect, don't be afraid to stand your ground! Maintainers are not always correct.
- While we do *not* adhere to the terms of a formal code of conduct, you are expected to treat other developers, contributors, and community members respectfully.
- You **must** have basic knowledge of [Git](https://git-scm.com/learn). Knowing how to manage your branches and follow proper fork policies is a necessity.

### Pull Requests

Pull requests are only to be merged by core developers when properly tested and discussions conclude on GitHub or other communication channels. Labels are recommended but not required. However, all PRs MUST be namespaced and optionally typed:

```txt
[cmake] refactor: CPM over submodules
[desktop] feat: implement firmware install from ZIP
[hle] stub fw20 functions
[core] test: raise maximum CPU cores to 6
[cmake, core] Unbreak FreeBSD Building Process
```

- The level of namespacing is generally left to the committer's choice.
- However, we never recommend going more than two levels *except* in `hle`, in which case you may go as many as four levels depending on the specificity of your changes.
- Ocassionally, up to two additional namespaces may be provided for more clarity.
  - Changes that affect the entire project (sans CMake changes) should be namespaced as `meta`.
- Maintainers are permitted to change namespaces at will.
- Commits within PRs are not required to be namespaced, but it is highly recommended.

### Where do I start?

Anywhere you like! If you are facing an issue and want to fix it, go ahead. For new features, you are heavily encouraged to open a feature request on [Kuro Issues](https://github.com/earenbaz80/Kuro/issues) first, discussing the motivations, potential implementation, and user flow of your desired feature. Our UI/UX designers will work with you to refine your feature before you actually choose to implement it.

You may also search for open issues on [GitHub](https://github.com/earenbaz80/Kuro/issues). For larger features/refactors, you should first express your interest in the issue to ensure another developer isn't already working on it.

### Great! Can I contribute already?

There are a few ways to contribute.

- Submit pull requests on [GitHub](https://github.com/earenbaz80/Kuro/pulls)
  - Fork the repository and create your branch from `main`.
  - Open a pull request against `main` and explain what your change does.
  - Your fork must be public, otherwise the CI workflow will not run on your pull request.
- Open an [issue](https://github.com/earenbaz80/Kuro/issues) to report bugs or request features.
- Share patches or findings in an issue on [Kuro Issues](https://github.com/earenbaz80/Kuro/issues).

To test your changes, ensure to read the [build documentation](./docs/Build.md) for your specific platform(s) to ensure everything compiles and works properly. You should also make sure that your branch is up-to-date with the upstream `main` branch before opening a pull request. **You** are responsible for ensuring that your contribution does what it says and doesn't break everything else horribly.

## Non-code Contributions

Alongside the other contribution methods listed up top, you can also choose to contribute through documentation, organization, or community guides. These can be done either through the code contribution methods described above, or created externally and shared in [Kuro Issues](https://github.com/earenbaz80/Kuro/issues).

If you have an external tool or page that you believe would be handy to link from Kuro, open an issue on [Kuro Issues](https://github.com/earenbaz80/Kuro/issues).
