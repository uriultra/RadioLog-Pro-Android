import sys

def check_brackets(file_path):
    with open(file_path, 'r') as f:
        lines = f.readlines()
        
    stack = []
    for i, line in enumerate(lines):
        for j, char in enumerate(line):
            if char == '{':
                stack.append((i+1, j+1))
            elif char == '}':
                if stack:
                    start_i, start_j = stack.pop()
                    if start_i == 532:
                        print(f"Column's '{{' at line {start_i} closed by '}}' at line {i+1}")

check_brackets('app/src/main/java/com/example/ui/screens/QsoEditScreen.kt')
