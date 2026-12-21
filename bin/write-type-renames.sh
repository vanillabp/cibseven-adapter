#!/usr/bin/env bash
#
# Writes the list of type renames and the rules for imports of nested types into
# rewrite/vanillabp-cibseven.yml.
#
# The recipe in that file renames every class of the Camunda 7 adapter whose name contains
# 'Camunda7'. OpenRewrite wants one ChangeType entry per class, and the classes change with
# every Camunda 7 release. So this script reads the classes from the sources and writes the
# entries between the two marker lines of the recipe. Everything outside the markers stays as
# it is.
#
# Only top-level types are listed: one per file, named like the file. A nested type such as
# 'Camunda7TaskInvocationContext' is renamed by the text rule 'Camunda7' -> 'CibSeven' of the
# same recipe, which runs after the type renames.
#
# The second list holds one rule for each import of a nested type from the file's own package,
# such as 'import io.vanillabp.camunda7.sync.Camunda7ExpressionIdentifiers.Placement;' in a
# file of the package 'io.vanillabp.camunda7.sync'. ChangePackage drops such an import where it
# cannot resolve the type, and in the tests it cannot. The rule puts the import back where it is
# missing. The recipe file says more about it.
#
# A test class whose name contains 'Cibseven' is a stand-in for a CIB seven adapter in the
# tests of the Camunda 7 adapter. Here it stands in for Operaton, because this adapter already
# has the type 'cibseven' (see the recipe 'TheForkDoublesOfTheCamunda7Tests').
#
# Usage: bin/write-type-renames.sh <source tree> <recipe file>
#   <source tree>  the Camunda 7 sources, before the recipe ran
#   <recipe file>  rewrite/vanillabp-cibseven.yml

set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "Usage: $0 <source tree> <recipe file>" >&2
  exit 2
fi
tree=$1
recipe=$2

# Replaces the lines between the marker lines '# BEGIN <name>, written by
# bin/write-type-renames.sh' and '# END <name>' of the recipe with the lines of a file.
write_between_markers() {
  local name=$1 lines=$2
  local begin="# BEGIN $name, written by bin/write-type-renames.sh" end="# END $name"
  if ! /usr/bin/grep -qxF "  $begin" "$recipe" || ! /usr/bin/grep -qxF "  $end" "$recipe"; then
    echo "$recipe has no marker lines '$begin' and '$end'." >&2
    exit 1
  fi
  awk -v begin="$begin" -v end="$end" -v lines="$lines" '
    $0 == "  " begin { print; while ((getline line < lines) > 0) print line; skipping = 1; next }
    $0 == "  " end { skipping = 0 }
    !skipping { print }
  ' "$recipe" > "$recipe.new"
  mv "$recipe.new" "$recipe"
}

entries=$(mktemp)
imports=$(mktemp)
trap 'rm -f "$entries" "$imports"' EXIT

# Prints one ChangeType entry for each Java file named on stdin. The first argument is the
# part of the class name to replace, the second what it becomes.
write_entries() {
  local from=$1 to=$2 file package old new
  while read -r file; do
    package=$(sed -n 's/^package \([a-zA-Z0-9_.]*\);.*/\1/p' "$file" | head -1)
    if [ -z "$package" ]; then
      echo "$file has no package line." >&2
      exit 1
    fi
    old=$(basename "$file" .java)
    new=${old//$from/$to}
    cat <<ENTRY
  - org.openrewrite.java.ChangeType:
      oldFullyQualifiedTypeName: ${package}.${old}
      newFullyQualifiedTypeName: ${package}.${new}
ENTRY
  done
}

# sorted by path, so the same sources always give the same file
{
  find "$tree" -path '*/src/*' -name '*Camunda7*.java' -not -path '*/target/*' | LC_ALL=C sort |
    write_entries Camunda7 CibSeven
  find "$tree" -path '*/src/test/*' -name '*Cibseven*.java' -not -path '*/target/*' |
    LC_ALL=C sort | write_entries Cibseven Operaton
} > "$entries"

# One rule for each import of a nested type from the file's own package. The rule finds the
# file by its path, with a '*' where the type renames and ChangePackage change the path. It
# does nothing where an import of the same simple name is still there, so a file in which
# OpenRewrite kept the import stays as it is. That simple name may be renamed already, so
# the rule takes the old and the new name. The import goes in before the first import, in
# the old names: the text rules rename it, and Spotless puts it in order.
find "$tree" -path '*/src/*' -name '*.java' -not -path '*/target/*' | LC_ALL=C sort |
  while read -r file; do
    package=$(sed -n 's/^package \([a-zA-Z0-9_.]*\);.*/\1/p' "$file" | head -1)
    [ -n "$package" ] || continue
    pattern=${file#"$tree"/}
    pattern=$(printf '%s' "$pattern" | sed 's/[Cc]amunda7\|Cibseven/*/g')
    sed -n "s/^import \(${package//./\\.}\.[A-Z][A-Za-z0-9_]*\.[A-Za-z0-9_.]*\);.*/\1/p" "$file" |
      while read -r type; do
        simple=$(printf '%s' "${type##*.}" | sed 's/Camunda7/(?:Camunda7|CibSeven)/g; s/Cibseven/(?:Cibseven|Operaton)/g')
        cat <<ENTRY
  - org.openrewrite.text.FindAndReplace:
      find: '(?s)\A(?!.*\nimport [\w.]+\.${simple};)(.*?\n)(import )'
      replace: "\$1import ${type};\\n\$2"
      caseSensitive: true
      regex: true
      filePattern: '${pattern}'
ENTRY
      done
  done > "$imports"

write_between_markers 'type renames' "$entries"
write_between_markers 'nested type imports' "$imports"
echo "$(/usr/bin/grep -c 'ChangeType:' "$entries") type renames and" \
  "$(/usr/bin/grep -c 'FindAndReplace:' "$imports") imports of nested types written into $recipe"
