import json
import os
from urllib.parse import urlencode
from urllib.request import Request, urlopen


do_not_transfer = {
    'good first issue',
    'good second issue',
    'imported from old code repo',
    'help wanted',
    'duplicate',
    'invalid',
    'question',
    'to be reviewed',
}

repo = os.environ.get('GITHUB_REPO', '')
github_token = os.environ.get('GITHUB_TOKEN', '')


def api_request(path, data=None):
    headers = {
        'Accept': 'application/vnd.github+json',
        'Authorization': 'Bearer ' + github_token,
        'Content-Type': 'application/json',
    }
    request = Request(
        'https://api.github.com' + path,
        data=json.dumps(data).encode() if data is not None else None,
        headers=headers,
    )
    with urlopen(request, timeout=30) as response:
        result = json.load(response)
    if isinstance(result, dict) and result.get('errors'):
        raise RuntimeError(result['errors'])
    return result


def get_pages(path):
    page = 1
    while True:
        items = api_request(path + '?' + urlencode({'per_page': 100, 'page': page}))
        yield from items
        if len(items) < 100:
            break
        page += 1


def get_linked_issues(pr_number):
    owner, name = repo.split('/')
    cursor = None
    while True:
        response = api_request('/graphql', {
            'query': '''
                query($owner: String!, $name: String!, $number: Int!, $cursor: String) {
                  repository(owner: $owner, name: $name) {
                    pullRequest(number: $number) {
                      closingIssuesReferences(first: 100, after: $cursor) {
                        nodes { number repository { nameWithOwner } }
                        pageInfo { hasNextPage endCursor }
                      }
                    }
                  }
                }
            ''',
            'variables': {'owner': owner, 'name': name, 'number': pr_number, 'cursor': cursor},
        })
        issues = response['data']['repository']['pullRequest']['closingIssuesReferences']
        for issue in issues['nodes']:
            if issue['repository']['nameWithOwner'].lower() == repo.lower():
                yield issue['number']
        if not issues['pageInfo']['hasNextPage']:
            break
        cursor = issues['pageInfo']['endCursor']


def get_issue_labels(issue_number):
    return {label['name'] for label in get_pages(f'/repos/{repo}/issues/{issue_number}/labels')}


def transfer_issue_labels(pr_number):
    labels = set()
    for issue in get_linked_issues(pr_number):
        labels.update(get_issue_labels(issue))
    missing_labels = labels - do_not_transfer - get_issue_labels(pr_number)
    if missing_labels:
        print(f'adding {sorted(missing_labels)} to PR #{pr_number}')
        api_request(f'/repos/{repo}/issues/{pr_number}/labels', {'labels': sorted(missing_labels)})


def main():
    if not repo or not github_token:
        raise RuntimeError('GITHUB_REPO and GITHUB_TOKEN are required')
    for pr in get_pages(f'/repos/{repo}/pulls'):
        transfer_issue_labels(pr['number'])


if __name__ == '__main__':
    main()
