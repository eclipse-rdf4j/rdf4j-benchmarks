# Berlin SPARQL Benchmark (BSBM) query templates

The files in `explore/`, `bi/` and `update/` are copied from the BSBM tools (bsbmtools) source repository, SVN revision
r81, directories `trunk/queries/explore/`, `trunk/queries/bi/` and `trunk/queries/update/`
(https://sourceforge.net/p/bsbmtools/code/81/tree/trunk/queries/):

- `query<N>.txt`: the query templates;
- `query<N>desc.txt`: the parameter type of each template placeholder;
- `querymix.txt`: the order of the templates in one query mix.

Line endings were normalized to LF. In `explore/query*.txt`, blank lines between the prefix declarations and the query
body were normalized. The text is otherwise unchanged.

BSBM tools are licensed under the Apache License, Version 2.0 (https://www.apache.org/licenses/LICENSE-2.0), as stated on
https://sourceforge.net/projects/bsbmtools/ (relicensed to Apache 2.0 in SVN r80). Copyright remains with the BSBM
authors.
Berlin SPARQL Benchmark: http://wifo5-03.informatik.uni-mannheim.de/bizer/berlinsparqlbenchmark/
