import csv

with open('target/site/jacoco/jacoco.csv') as f:
    reader = csv.DictReader(f)
    pkgs = {}
    for row in reader:
        pkg = row['PACKAGE']
        if pkg not in pkgs:
            pkgs[pkg] = {'inst_missed': 0, 'inst_covered': 0,
                         'branch_missed': 0, 'branch_covered': 0,
                         'line_missed': 0, 'line_covered': 0,
                         'method_missed': 0, 'method_covered': 0}
        pkgs[pkg]['inst_missed'] += int(row['INSTRUCTION_MISSED'])
        pkgs[pkg]['inst_covered'] += int(row['INSTRUCTION_COVERED'])
        pkgs[pkg]['branch_missed'] += int(row['BRANCH_MISSED'])
        pkgs[pkg]['branch_covered'] += int(row['BRANCH_COVERED'])
        pkgs[pkg]['line_missed'] += int(row['LINE_MISSED'])
        pkgs[pkg]['line_covered'] += int(row['LINE_COVERED'])
        pkgs[pkg]['method_missed'] += int(row['METHOD_MISSED'])
        pkgs[pkg]['method_covered'] += int(row['METHOD_COVERED'])

total_inst_missed, total_inst_covered = 0, 0
total_line_missed, total_line_covered = 0, 0
total_branch_missed, total_branch_covered = 0, 0
total_method_missed, total_method_covered = 0, 0

print(f"{'Package':40s} {'Inst':>7s} {'Line':>7s} {'Branch':>7s} {'Method':>7s}")
print("-" * 75)
for pkg, d in sorted(pkgs.items()):
    inst_total = d['inst_missed'] + d['inst_covered']
    line_total = d['line_missed'] + d['line_covered']
    branch_total = d['branch_missed'] + d['branch_covered']
    method_total = d['method_missed'] + d['method_covered']
    inst_pct = d['inst_covered'] / inst_total * 100 if inst_total > 0 else 0
    line_pct = d['line_covered'] / line_total * 100 if line_total > 0 else 0
    branch_pct = d['branch_covered'] / branch_total * 100 if branch_total > 0 else 0
    method_pct = d['method_covered'] / method_total * 100 if method_total > 0 else 0
    print(f"{pkg:40s} {inst_pct:6.1f}% {line_pct:6.1f}% {branch_pct:6.1f}% {method_pct:6.1f}%")
    total_inst_missed += d['inst_missed']
    total_inst_covered += d['inst_covered']
    total_line_missed += d['line_missed']
    total_line_covered += d['line_covered']
    total_branch_missed += d['branch_missed']
    total_branch_covered += d['branch_covered']
    total_method_missed += d['method_missed']
    total_method_covered += d['method_covered']

print("-" * 75)
ti = total_inst_missed + total_inst_covered
tl = total_line_missed + total_line_covered
tb = total_branch_missed + total_branch_covered
tm = total_method_missed + total_method_covered
print(f"{'TOTAL':40s} {total_inst_covered/ti*100:6.1f}% {total_line_covered/tl*100:6.1f}% {total_branch_covered/tb*100:6.1f}% {total_method_covered/tm*100:6.1f}%")
