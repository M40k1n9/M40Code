# M40Code Reintegration Boundary

## Goal

Define the seam for later reintegrating standalone M40Code into a future dual-engine host without re-copying internal packages from the original host repository.

## Preferred integration contract

The future host should consume M40Code through a single engine facade and filesystem-based inputs/outputs.

### Input contract
- Target path: project directory or artifact path to scan
- Rule directory: one primary rules directory plus optional extra directories
- Output directory: writable working directory for Neo4j files, JSP generated Java, and findings output
- Execution limits:
  - max rules
  - max rows per rule

### Runtime config contract
The host should provide the equivalent of the following settings, whether via properties file, CLI flags, or Java config object:
- `m40code.build.target`
- `m40code.output.directory`
- `m40code.chanzi.rules.directory`
- `m40code.chanzi.rules.directories`
- `m40code.chanzi.maxRules`
- `m40code.chanzi.maxRowsPerRule`
- `m40code.neo4j.chanzi.directory`
- `m40code.findings.file`

## Java API seam

Preferred facade:
- `ChanziEngine#runAndCollect(int maxRules, int maxRowsPerRule)` for structured vulnerabilities
- `FindingNormalizer#fromChanzi(...)` to normalize raw CHANZI findings
- `FindingsWriter#write(...)` to persist normalized findings

Future cleanup target:
- introduce an explicit `M40CodeEngine` facade that wraps the above and provides a narrower stable integration surface

## CLI seam

If a CLI is added later, it should do only these things:
1. load M40Code config
2. execute M40Code engine
3. write findings report

It should not embed any dual-engine orchestration logic.

## What the future dual-engine host must NOT do
- must not reach into internal analysis packages directly
- must not copy M40Code source files into the host repo
- must not depend on legacy CSV output behavior
- must not directly manipulate CHANZI graph builders individually

## What the future dual-engine host MAY do
- invoke M40Code as a separate module or library
- merge findings after M40Code finishes
- manage shared target/config discovery outside M40Code

## Current standalone status
- package naming has been migrated to `m40code.*`
- legacy compatibility stubs tied to prior host naming have been removed
- config helpers still use `GlobalConfiguration`

These seams are acceptable for the current standalone module, but can be narrowed further before final reintegration.
