import unittest
from unittest.mock import call, patch

import script


class LabelTransferTest(unittest.TestCase):
    def setUp(self):
        self.repo = patch.object(script, 'repo', 'OpenRefine/OpenRefine')
        self.repo.start()
        self.addCleanup(self.repo.stop)

    @patch.object(script, 'api_request')
    def test_paginated_rest_results(self, request):
        request.side_effect = [[{'number': i} for i in range(100)], [{'number': 100}]]
        result = list(script.get_pages('/repos/OpenRefine/OpenRefine/pulls'))
        self.assertEqual(len(result), 101)
        self.assertEqual(request.call_args_list, [
            call('/repos/OpenRefine/OpenRefine/pulls?per_page=100&page=1'),
            call('/repos/OpenRefine/OpenRefine/pulls?per_page=100&page=2'),
        ])

    @patch.object(script, 'api_request')
    def test_linked_issues_are_paginated_and_scoped_to_repository(self, request):
        def result(nodes, has_next, cursor):
            return {'data': {'repository': {'pullRequest': {'closingIssuesReferences': {
                'nodes': nodes, 'pageInfo': {'hasNextPage': has_next, 'endCursor': cursor},
            }}}}}

        request.side_effect = [
            result([
                {'number': 1, 'repository': {'nameWithOwner': 'openrefine/openrefine'}},
                {'number': 2, 'repository': {'nameWithOwner': 'other/repo'}},
            ], True, 'next'),
            result([{'number': 3, 'repository': {'nameWithOwner': 'OpenRefine/OpenRefine'}}], False, None),
        ]
        self.assertEqual(list(script.get_linked_issues(10)), [1, 3])
        self.assertIsNone(request.call_args_list[0].args[1]['variables']['cursor'])
        self.assertEqual(request.call_args_list[1].args[1]['variables']['cursor'], 'next')

    @patch.object(script, 'api_request')
    @patch.object(script, 'get_issue_labels')
    @patch.object(script, 'get_linked_issues', return_value=iter([1, 2]))
    def test_adds_only_missing_allowed_labels(self, issues, labels, request):
        labels.side_effect = [{'bug', 'good first issue'}, {'bug', 'feature'}, {'feature', 'existing'}]
        script.transfer_issue_labels(10)
        request.assert_called_once_with('/repos/OpenRefine/OpenRefine/issues/10/labels', {'labels': ['bug']})

    @patch.object(script, 'api_request')
    @patch.object(script, 'get_issue_labels', return_value={'bug'})
    @patch.object(script, 'get_linked_issues', return_value=iter([1]))
    def test_no_write_when_labels_already_present(self, issues, labels, request):
        script.transfer_issue_labels(10)
        request.assert_not_called()

    @patch.object(script, 'github_token', 'test-token')
    @patch.object(script, 'api_request')
    def test_main_transfers_labels_for_open_pull_requests(self, request):
        request.side_effect = [
            [{'number': 10}],
            {'data': {'repository': {'pullRequest': {'closingIssuesReferences': {
                'nodes': [{'number': 1, 'repository': {'nameWithOwner': 'OpenRefine/OpenRefine'}}],
                'pageInfo': {'hasNextPage': False, 'endCursor': None},
            }}}}},
            [{'name': 'bug'}, {'name': 'help wanted'}],
            [{'name': 'existing'}],
            [{'name': 'existing'}, {'name': 'bug'}],
        ]
        script.main()
        self.assertEqual(request.call_args_list[-1],
                         call('/repos/OpenRefine/OpenRefine/issues/10/labels', {'labels': ['bug']}))
        self.assertEqual(request.call_count, 5)


if __name__ == '__main__':
    unittest.main()
