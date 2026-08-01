// Training Jenkinsfile template

pipeline {
    agent any

    triggers {
        githubPush()
    }

    parameters {
        string(name: 'IMAGE_TAG',
               defaultValue: '',
               description: 'Required only for preprod/prod')
    }

    options {
        buildDiscarder(logRotator(numToKeepStr: '30'))
        timestamps()
    }

    tools {
        maven 'maven_3.9.16'
    }

    environment {
        AWS_ACCOUNT_ID = "445842764710"
        REGION = "ap-south-1"
        REPOSITORY = "mshopping"
        ECR_URL = "${AWS_ACCOUNT_ID}.dkr.ecr.${REGION}.amazonaws.com"
        DEV_IMAGE_TAG = "dev-mshopping-v1.${BUILD_NUMBER}"
    }

    stages {

        stage('Build & Deploy DEV') {
            when { branch 'dev' }
            stages {

                stage('Build') {
                    steps {
                        sh 'mvn clean package'
                    }
                }

                stage('Docker Build') {
                    steps {
                        sh 'docker build -t ${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG} .'
                    }
                }

                stage('Push Image') {
                    steps {
                        withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {
                            sh 'docker push ${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG}'
                        }
                    }
                }

                stage('Deploy DEV') {
                    steps {
                        script {

                            def deploymentExists = sh(
                                script: "kubectl get deployment dev-mshopping-deployment -n dev-mshopping >/dev/null 2>&1",
                                returnStatus: true
                            )

                            if (deploymentExists != 0) {

                                echo "========================================="
                                echo "First Deployment Detected"
                                echo "Creating Kubernetes Resources..."
                                echo "========================================="

                                sh """
                                    sed -i 's|<latest>|${DEV_IMAGE_TAG}|g' kubernetes/dev/05-deployment.yaml

                                    kubectl apply -f kubernetes/dev/
                                """

                            } else {

                                echo "========================================="
                                echo "Deployment Exists"
                                echo "Updating Docker Image..."
                                echo "========================================="

                                sh """
                                    kubectl set image deployment/dev-mshopping-deployment \
                                    mshopping=${ECR_URL}/${REPOSITORY}:${DEV_IMAGE_TAG} \
                                    -n dev-mshopping
                                """
                            }

                            sh """
                                kubectl rollout status deployment/dev-mshopping-deployment \
                                -n dev-mshopping \
                                --timeout=300s
                            """
                        }
                    }
                }

                stage('Restart if ConfigMap Changed') {
                    steps {
                        script {

                            def deploymentExists = sh(
                                script: "kubectl get deployment dev-mshopping-deployment -n dev-mshopping >/dev/null 2>&1",
                                returnStatus: true
                            )

                            if (deploymentExists == 0) {

                                def changed = sh(
                                    script: "git diff --name-only HEAD^ HEAD | grep -q 'kubernetes/dev/06-configmap.yaml'",
                                    returnStatus: true
                                )

                                if (changed == 0) {

                                    echo "ConfigMap Changed. Restarting Deployment..."

                                    sh """
                                        kubectl rollout restart deployment/dev-mshopping-deployment \
                                        -n dev-mshopping
                                    """

                                    sh """
                                        kubectl rollout status deployment/dev-mshopping-deployment \
                                        -n dev-mshopping \
                                        --timeout=300s
                                    """

                                } else {
                                    echo "No ConfigMap Changes."
                                }

                            }
                        }
                    }
                }
            }
        }

        stage('Deploy PREPROD') {
            when { branch 'preprod' }
            steps {
                script {
                    if (!params.IMAGE_TAG?.trim()) {
                        error("IMAGE_TAG is mandatory")
                    }

                    def target = params.IMAGE_TAG.replace("dev-","preprod-")

                    withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {

                        sh "docker manifest inspect ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG}"

                        sh '''
                        docker pull ${ECR_URL}/${REPOSITORY}:${IMAGE_TAG}
                        '''

                        sh "docker tag ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG} ${ECR_URL}/${REPOSITORY}:${target}"
                        sh "docker push ${ECR_URL}/${REPOSITORY}:${target}"

                        def deploymentExists = sh(
                            script: "kubectl get deployment preprod-mshopping-deployment -n preprod-mshopping >/dev/null 2>&1",
                            returnStatus: true
                        )

                        if (deploymentExists != 0) {

                            echo "========================================="
                            echo "First Deployment Detected (PREPROD)"
                            echo "Creating Kubernetes Resources..."
                            echo "========================================="

                            sh """
                                sed -i 's|<latest>|${target}|g' kubernetes/preprod/05-deployment.yaml

                                kubectl apply -f kubernetes/preprod/
                            """

                        } else {

                            echo "========================================="
                            echo "Deployment Exists (PREPROD)"
                            echo "Updating Docker Image..."
                            echo "========================================="

                            sh "kubectl set image deployment/preprod-mshopping-deployment mshopping=${ECR_URL}/${REPOSITORY}:${target} -n preprod-mshopping"
                        }

                        sh "kubectl rollout status deployment/preprod-mshopping-deployment -n preprod-mshopping --timeout=300s"
                    }
                }
            }
        }

        stage('Deploy PROD') {
            when { branch 'prod' }
            steps {
                input message: 'Deploy to Production?', ok: 'Deploy'
                script {
                    if (!params.IMAGE_TAG?.trim()) {
                        error("IMAGE_TAG is mandatory")
                    }

                    def target = params.IMAGE_TAG.replace("preprod-","prod-")

                    withDockerRegistry([credentialsId: 'ecr:ap-south-1:ecr-credentials', url: "https://${ECR_URL}"]) {

                        sh "docker manifest inspect ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG}"
                        sh "docker pull ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG}"
                        sh "docker tag ${ECR_URL}/${REPOSITORY}:${params.IMAGE_TAG} ${ECR_URL}/${REPOSITORY}:${target}"
                        sh "docker push ${ECR_URL}/${REPOSITORY}:${target}"

                        def deploymentExists = sh(
                            script: "kubectl get deployment prod-mshopping-deployment -n prod-mshopping >/dev/null 2>&1",
                            returnStatus: true
                        )

                        if (deploymentExists != 0) {

                            echo "========================================="
                            echo "First Deployment Detected (PROD)"
                            echo "Creating Kubernetes Resources..."
                            echo "========================================="

                            sh """
                                sed -i 's|<latest>|${target}|g' kubernetes/prod/05-deployment.yaml

                                kubectl apply -f kubernetes/prod/
                            """

                        } else {

                            echo "========================================="
                            echo "Deployment Exists (PROD)"
                            echo "Updating Docker Image..."
                            echo "========================================="

                            sh "kubectl set image deployment/prod-mshopping-deployment mshopping=${ECR_URL}/${REPOSITORY}:${target} -n prod-mshopping"
                        }

                        sh "kubectl rollout status deployment/prod-mshopping-deployment -n prod-mshopping --timeout=300s"
                    }
                }
            }
        }
    }

    post {
        failure {
            script {
                if (env.BRANCH_NAME == 'dev') {
                    sh 'kubectl rollout undo deployment/dev-mshopping-deployment -n dev-mshopping || true'
                }
                if (env.BRANCH_NAME == 'preprod') {
                    sh 'kubectl rollout undo deployment/preprod-mshopping-deployment -n preprod-mshopping || true'
                }
                if (env.BRANCH_NAME == 'prod') {
                    sh 'kubectl rollout undo deployment/prod-mshopping-deployment -n prod-mshopping || true'
                }
            }
        }

        always {
            sh 'docker image prune -f || true'
        }
    }
}